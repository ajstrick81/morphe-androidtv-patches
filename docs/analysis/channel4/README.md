# Channel 4 Android TV: recon notes (1.0.3)

Package `com.channel4.ondemand`, versionCode `103`, from the APKMirror `.apkm`
(uploaded 2024-12-10, still the newest TV build listed on 2026-12-28). The phone app uses
the same package name with its own version line (9.x) and is a different code base.

**No device test yet.** Channel 4 only streams in the UK and Ireland. What was checked
without a device, and what wasn't, is listed at the end.

## What the APK is

A 2 MB shell around a WebView, built on Google's "PSB wrapper"
(`external.androidtv.psbwrapper`). One dex, no native libraries, no player and no ad SDK.

- `PlayerActivity` loads `https://google.bsd.client.streaming.channel4.com/webapp/index.html`
  (deep links add `?udl=…`) and adds `WebAppWrapper/1.0.3 (Google TV; …)` to the user agent.
  The web app uses that to pick its Google TV package.
- `PSBWrapperWebViewClient` is the only `WebViewClient`. It overrides `onPageStarted`,
  `onPageFinished` and `onReceivedError`, but **not** `shouldInterceptRequest`.
- **Any** failed request before the first page has finished loading replaces the app with
  its "Connection Error" page (`onReceivedError` doesn't check for the main frame). Ad
  requests must therefore be answered, never failed. DNS blocking can trip this.
- Video plays inside the page (Shaka Player, Widevine).

## Where the ads are

All in the web app (26.2.0 when checked). For each on-demand programme it makes **one**
FreeWheel request and builds everything from the answer: pre-rolls, mid-rolls and their
scrubber markers, and pause ads.

1. The first try goes to Channel 4's ad proxy. Its address (`adServer`) comes from the
   playback API, so it isn't in the code. This request carries the user's sign-in token and
   custom `x-c4-*` headers.
2. If that fails for almost any reason, the app clears `adServer` and asks FreeWheel
   directly (`*.fwmrm.net/ad/g/1`).

Both use the same FreeWheel query: `nw`, `prof`, `csid`, `caid`, `resp=json`, and so on.
Blocking only one of the two leaves the other working.

An answer without ad slots is normal to the player. It logs "Playing Main Content" and
starts the programme. An error also ends in the programme, through the app's own `noAds`
state, but it counts as an error that the app may report to Channel 4.

There is no ad-blocker detection. The `adblock` matches in the bundle are the cookie
consent "roadblock".

Sponsor badges (main menu, programme pages) are plain images from FreeWheel (`resp=ad`).

**Live** is separate. The stream comes from the playback API, with server-side insertion
(Yospace) when Channel 4 switches it on. Breaks are part of the stream, so this patch
leaves live alone. Live URLs can carry some FreeWheel parameters, which is why the match
needs `resp=json` as well as `nw`, `csid` and `caid`.

## Seam chosen

Add `shouldInterceptRequest` to `PSBWrapperWebViewClient` and answer ad requests there:

| Request | Reply |
|---|---|
| Video ads: `resp=json` on `*.fwmrm.net`, or on any host with `nw`, `csid` and `caid` | `200 text/plain`, body `{}` |
| Everything else on `*.fwmrm.net` (badges, tracking pixels) | `200 image/gif`, 1x1 transparent |
| `OPTIONS` for either (CORS preflight) | `204` allowing the headers it asks for |
| Anything else | `null`: loads normally |

The reply format matters. The app reads the proxy's answer as an object but runs
`JSON.parse` on the text of FreeWheel's. Running Channel 4's own ad module against fake
replies gave:

| Reply | Proxy request | Direct request |
|---|---|---|
| `200 text/plain` `{}` | no ads, no error | no ads, no error |
| `200 application/json` `{}` | no ads, no error | error, then no ads |
| `204` | no ads, no error | error, then no ads |
| `403` or network error | **falls back to the direct request** | error, then no ads |

## Fallback if this stops working

The web app reads a `noads` flag from its own URL (`index.html?noads=1`). With it, the
on-demand player skips its ad request when it opens. Setting it means changing the start URL
in `DeepLinkActivity` and the player activity. It isn't used here because Channel 4 can see
it in the request and can drop it at any time, and because it only guards the request made
when the player opens. The player's own ad refresh doesn't check it, and neither do the
sponsor badges.

## Checked without a device

- The patch applies to the real `.apkm` with Morphe CLI 2.1.1 (patcher 2.3.0) and 2.9.0.
  Exactly one app class changes, by one added method.
- The patched classes, taken from the output APK, answer both ad requests and pass
  everything else through (playback API, manifests, segments, licence server, live).
- Channel 4's ad module returns zero pre-rolls, mid-rolls and pause ads for this patch's
  reply. The same test with a normal ad answer returns ads.

## Open questions for a device test

1. Does a programme start straight away, with no ads, no scrubber markers and nothing on
   pause? `adb logcat -s MORPHE-C4` should print `active: …` when the app opens and
   `no-ads reply (video): <host><path>` at least once per programme. That second line also
   reveals the ad proxy's host. If ads still play, run
   `adb shell setprop log.tag.MORPHE-C4 DEBUG`, restart the app and try again: it then also
   lists every host and path it let through.
2. Does autoplay into the next episode stay ad-free?
3. Do live channels still work? (Live is only offered in the UK.)
