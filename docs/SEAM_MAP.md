# Seam map

How each app delivers ads, where our patches cut in, and what proves it worked. Generated — do not edit by hand.

- **Code facts** (packages, targets, patches, fingerprints, runtime log lines) come from the sources via `node scripts/seam-map/extract.mjs`.
- **Mechanism notes** (engine, delivery, seam, device signature, drift) live in `docs/seam-map/overlay.json`.
- **Drift check** a new APK before building: `node scripts/seam-map/check.mjs <app> <apktool-output-dir>`. After an R8 rename, add `--deep --ref <last-good-apktool-dir>` to rank the renamed class first (it keeps its `.source` file name).
- Rebuild this page: `node scripts/seam-map/extract.mjs && node scripts/seam-map/render.mjs`.

**The four layers.** A seam is only understood when all four line up: *delivery* (how ads reach the player) → *code seam* (the fingerprint we match) → *patch evidence* (the log line our code prints when it acts) → *device signature* (what logcat shows when an ad actually plays). After an app update, patch evidence going quiet while the device signature appears is the fastest drift alarm.

## Engines

| Engine | Apps | How ads arrive | Seams that port within the family |
|---|---|---|---|
| **Google IMA / DAI client SDK** | paramount, tubi, rte, vix | The app's player asks Google's IMA SDK (client-side) or DAI (server-stitched pods) for ad breaks. The ad schedule surfaces in Java/Kotlin as cue points, ad-break lists or an AdsManager. | Empty the cue-point / ad-break accessor; neuter AdsManager.start; null the SSAI AdsLoader getter; redirect live pods to a slate. Seams found in one IMA app usually port to the next (Fox One = Tubi-class). |
| **Server-side stitching (SSAI) via manifest** | hbomax, pluto, espn, peacock, discoveryplus, tvunplugged | The CDN stitches ads into the stream itself. The only client-visible trace is the manifest (ad periods, DateRanges, ID3/beacon tags) and the host names that serve it. | Force a clean manifest (origin block, CDN fallback, ad-free URL swap); strip ad periods; or, for live passthrough SSAI, detect the break and MASK it (slate + mute). |
| **Proprietary native / JS ad engine** | primevideo, netflix, disney, channel4, twitchatv, mediaset, mediasetspain, joyn | The ad decision lives in the app's own runtime — a native library, a JS VM inside a .so, or a WebView — not in a standard SDK. | Find where the ad schedule crosses into the player (a response buffer, a JS function, an insertion-point accessor) and empty it there; native seams need re-pointing per version. |

## Coverage

| App | Engine | Targets | Patches | Fingerprints | Patch evidence logged | Device signature known |
|---|---|---|---:|---:|---|---|
| [bbciplayer](#bbciplayer) | ? |  | 1 | 2 | **no** | **no** |
| [channel4](#channel4) | Proprietary native / JS ad engine | 1.0.3 | 1 | 1 | yes (4 lines) | **no** |
| [discoveryplus](#discoveryplus) | Server-side stitching (SSAI) via manifest | 22.1.0.71 | 4 | 6 | yes (3 lines) | yes |
| [disney](#disney) | Proprietary native / JS ad engine | 26.20.0+rc3-2026.11.02, 26.16.0+rc2-2026.09.08, 26.12.1+rc1-2026.07.15 | 2 | 6 | **no** | yes |
| [espn](#espn) | Server-side stitching (SSAI) via manifest | 6.14.0, 6.11.1 | 4 | 8 | yes (51 lines) | **no** |
| [f1tv](#f1tv) | ? | 3.0.49.4-SP166.4.1-release-R54.2-tv | 1 | 5 | **no** | **no** |
| [future](#future) | ? | 19.7, 20.1 | 2 | 5 | **no** | **no** |
| [hbomax](#hbomax) | Server-side stitching (SSAI) via manifest | 7.14.0.69, 7.9.0.61, 7.7.0.78, 7.5.0.73, 7.2.0.41 | 5 | 13 | yes (23 lines) | **no** |
| [joyn](#joyn) | Proprietary native / JS ad engine | 6.5.2-ATV-605282491 | 1 | 1 | **no** | **no** |
| [mediaset](#mediaset) | Proprietary native / JS ad engine | 8.1.20, 8.1.13 | 1 | 1 | yes (2 lines) | **no** |
| [mediasetspain](#mediasetspain) | Proprietary native / JS ad engine | 8.1.20, 8.1.19 | 1 | 1 | **no** | **no** |
| [netflix](#netflix) | Proprietary native / JS ad engine | 13.0.1 build 25028, 13.2.1 build 27207, 13.2.2 build 27250, 13.2.2, 13.2.3 build 27285 | 8 | 3 | **no** | **no** |
| [paramount](#paramount) | Google IMA / DAI client SDK | 17.3.0, 16.19.0, 16.17.0, 16.12.0, 16.8.0 | 1 | 3 | **no** | **no** |
| [peacock](#peacock) | Server-side stitching (SSAI) via manifest | 7.8.100, 7.10.102, 7.11.200 | 3 | 10 | yes (6 lines) | **no** |
| [pluto](#pluto) | Server-side stitching (SSAI) via manifest | 5.66.0-leanback, 17.6.0, 17.3.0 | 6 | 11 | yes (31 lines) | yes |
| [primevideo](#primevideo) | Proprietary native / JS ad engine | 6.23.23+v15.5.0.70-armv7a, 6.24.7+v16.0.0.332-allAbis, 6.24.13+v16.0.1.93-allAbis, 6.24.15+v16.0.1.422-allAbis | 8 | 12 | yes (94 lines) | yes |
| [raiplay](#raiplay) | ? | 5.0.1, 5.0.0 | 3 | 3 | **no** | **no** |
| [rte](#rte) | Google IMA / DAI client SDK | 3.160.3 | 1 | 3 | **no** | **no** |
| [tubi](#tubi) | Google IMA / DAI client SDK | 10.49.5000, 10.40.5000 | 2 | 21 | yes (2 lines) | **no** |
| [tvunplugged](#tvunplugged) | Server-side stitching (SSAI) via manifest | 3.83.01 | 1 | 3 | yes (14 lines) | **no** |
| [twitchatv](#twitchatv) | Proprietary native / JS ad engine | 13.0.0.2 | 2 | 2 | yes (22 lines) | **no** |
| [vix](#vix) | Google IMA / DAI client SDK | 4.46.0_tv, 4.47.2_tv, 4.50.1_tv, 4.51.0_tv, 4.52.0_tv | 3 | 3 | yes (1 lines) | **no** |
| [xumo](#xumo) | ? | 4.9.147 | 1 | 2 | **no** | **no** |
| [youtubetv](#youtubetv) | ? | 7.31.300, 7.05.301 | 4 | 7 | yes (4 lines) | **no** |

## bbciplayer

**Package** `bbc.iplayer.android` · **Targets** — · **Engine** unclassified

| Layer | |
|---|---|
| Runtime | _unknown_ |
| Delivery | _unknown_ |
| Code seam | _unknown_ |
| Patch action | _unknown_ |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Make iPlayer work on more TVs _(opt-in)_ | `BbcFeatureCheckFingerprint` | `pm/PackageManager`.`bbcFeature` | `Z` |  | replaceInstruction `const/16 v$register, 0x1` |
| Make iPlayer work on more TVs _(opt-in)_ | `WebViewUserAgentFingerprint` | `lang/String`.`onCreate` | `V` |  | replaceInstruction `const/16 v${register(1)}, 0x0` |

</details>

## channel4

**Package** `com.channel4.ondemand` · **Targets** `1.0.3` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | Thin native shell (Google's PSB wrapper, `external.androidtv.psbwrapper`): a WebView runs Channel 4's remote web app (google.bsd.client.streaming.channel4.com/webapp/, version 26.2.0 when checked), which also plays the video (Shaka + Widevine in the page). No ad SDK in the APK. |
| Delivery | Client-side for on-demand: one FreeWheel ad request per play (resp=json), sent to Channel 4's own ad proxy and retried directly on *.fwmrm.net if the proxy fails. Pre-rolls, mid-rolls and pause ads all come from that one answer. Sponsor badges are FreeWheel images. Live is a separate, stream-stitched path (Yospace when enabled). |
| Code seam | The shell's WebViewClient (PSBWrapperWebViewClient). It has no `shouldInterceptRequest` override, so the patch adds one. |
| Patch action | Answer FreeWheel video ad requests with 200 text/plain `{}` (no ad slots) and badges/pixels with a blank image. The player then goes straight to the programme. |
| Patch evidence | logcat tag MORPHE-C4: `no-ads reply (video): <host><path>`. |
| Device signature | _unknown_ |
| Drift history | The APK rarely changes (1.0.3 is from December 2024). The ad logic is remote JS and can change without an APK update. Fallback seam: the web app's own `noads` URL flag, which makes the on-demand player skip its first ad request. |

**Gaps:** Not played on a device yet (Channel 4 only streams in the UK and Ireland). · Device signature not captured. · Ad proxy host not seen: it comes from the playback API after sign-in.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `WebViewClientFingerprint` | `(custom matcher)`.`onPageStarted` | `V` |  | passed to helper/list |

Runtime evidence (tags `MORPHE-C4`; first 12 of 4):

- I `active: watching the web player's requests` — Channel4AdBlocker.java:66
- D `passed: ` — Channel4AdBlocker.java:75
- I `no-ads reply (` — Channel4AdBlocker.java:87
- E `intercept failed; letting the request through` — Channel4AdBlocker.java:93

</details>

## discoveryplus

**Package** `com.discovery.dplay` · **Targets** `22.1.0.71` · **Engine** Server-side stitching (SSAI) via manifest

| Layer | |
|---|---|
| Runtime | WBD Bolt/Beam player shared with HBO Max (`com.discovery.player.*`, `com.wbd.beam.player.*`, `com.wbd.adtech.bolt.*`); UI is You.i Engine (`CYI*` native logs). |
| Delivery | SSAI: ads stitched server-side into the DASH stream; ad-break timeline built from the GMSS/AdSparx payload. Nonlinear (overlay/pause) ads fetched by BoltDynamicAdFetcher. |
| Code seam | `PlayableKt.getStreamInfo` (PRIMARY → FALLBACK remap), `TimelineStateKt.isAdBreakAlreadyWatched` (Beam GMSS seek mediator watched-state check), Bolt nonlinear request/fetch, live preroll entry builder. Free-tier gate: `IapManager.onStoreMarketplaceRetrievalCompleted` (Play storefront country → native PlatformIAPBroker → server-side welcome CTAs). |
| Patch action | Prefer the ad-free FALLBACK stream (verified present on the Italian free tier); otherwise mark every ad break watched so GmssSeekMediator.onRangeEnded skips it. Opt-in Store Country Override reports IT so the "Naviga gratis" free tier is offered. |
| Patch evidence | `I/DplayStreamSelector: remapping PRIMARY -> FALLBACK stream` on every stream lookup; `W/PlatformIAPBroker: Country code available: IT` with Store Country Override. |
| Device signature | Clean start: `c2.amlogic.avc.decoder.secure` from the first frame, BUFFERING → PLAYING at position 0 within ~1 s (onn 4K Plus, 2026-11-20). |
| Drift history | 22.1.0.71 is the first target. SsaiInfoTimelineBuilder is deliberately NOT suppressed (without a manifest filter the stitched ads would play as content). The welcome-screen options depend on the Google Play storefront country, not the IP: a US Play account or a re-signed app hides "Naviga gratis" even on an Italian IP (#334). |

**Gaps:** Mid-roll breaks not reached in device testing (three ~30 s plays). · Non-DRM titles not tested. · Store Country Override effect on subscribers outside Italy unknown (kept opt-in).

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| discovery+ - Prefer Ad-Free Stream | `DplayGetStreamInfoFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| discovery+ - Skip Ad Breaks | `DplayIsAdBreakAlreadyWatchedFingerprint` | `(custom matcher)`.— | `Z` |  | addInstructions `                 const/4 p0, 0x1                 return p0             ` |
| discovery+ - Disable Ads | `DplayBoltNonLinearAdsRequestWriteSelfFingerprint` | `(custom matcher)`.— | — |  | addInstructions `return-void` |
| discovery+ - Disable Ads | `DplayBoltDynamicAdFetcherInvokeSuspendFingerprint` | `(custom matcher)`.— | — |  | apply |
| discovery+ - Disable Ads | `DplayGenerateLiveTimelineEntriesForAdBreakFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| discovery+ - Store Country Override _(opt-in)_ | `DplayStoreMarketplaceFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `Store country set by Morphe patch` |

Runtime evidence (tags `DplayStreamSelector`; first 12 of 3):

- I `remapping PRIMARY -> FALLBACK stream` — DplayStreamSelector.java:44
- I `no FALLBACK stream (` — DplayStreamSelector.java:48
- W `preferFallbackType failed; using requested type` — DplayStreamSelector.java:50

</details>

## disney

**Package** `com.disney.disneyplus` · **Targets** `26.20.0+rc3-2026.11.02`, `26.16.0+rc2-2026.09.08`, `26.12.1+rc1-2026.07.15` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | Disney media player (legacy DSS SDK and new com.disney.dmp). |
| Delivery | VOD: SGAI/SSAI insertion points + ranges via `com.disney.dmp.internal.pbo.Insertion` (and the legacy DSS-SDK `Insertion`). LIVE is a SEPARATE channel: breaks arrive as HLS `#EXT-X-DATERANGE` interstitial tags (`CLASS=com.disney.media.break.v1` or `com.apple.hls.interstitial`) carrying START-DATE / END-DATE / PLANNED-DURATION / X-ASSET-LIST / X-COM-DISNEY-PAYLOAD, delivered to the player as `playlistRetrieved(DateTime, List<DateRange>)`. Live never travels through `Insertion`. |
| Code seam | VOD: `Insertion` accessors `getPoints()` / `getRanges()` (legacy + DMP variants). LIVE: `playlistRetrieved(DateTime, List<DateRange>)` — R8-minified to `Lssc;->g(Lorg/joda/time/DateTime;Ljava/util/List;)V` on 26.20 (interface `Lnmh;`, logging decorator `Ljcl;->g`); parsed entirely in Java, so bytecode-reachable. Not patched: see docs/DISNEY_LIVE_AD_DELIVERY.md. |
| Patch action | VOD: return empty insertion points/ranges -> no breaks scheduled. 26.16: obfuscated MEL pause layer -> pause ad made optional. LIVE: nothing shipped. Two gates (`cub.p:Li08`, `cub.j:Z`) choose client-side `scheduleLiveInterstitials` (removable by filtering the DateRange list) vs passthrough (nothing scheduled -> mask only, as ESPN does). The measured ESPN-in-Disney+ stream takes the passthrough branch. |
| Patch evidence | _unknown_ |
| Device signature | LIVE passthrough: one continuous decoder session over ~25 min — 0 `C2VdecComponent`/`CCodec` lines, 0 decoder `onStopDone`, 1 `WVCdm` op, `PLAYING(3)` throughout, strictly monotonic position. VOD baseline over a comparable span: 1,744 codec lines, 12 stops, 421 `WVCdm` ops. The app emits none of its own `p97.w` logging in release, so logcat shows zero ad vocabulary either way. |
| Drift history | Verified through 26.20.0+rc3-2026.11.02; 26.16 pause-ad needed an optional patch (#167). Live seam names `Lssc;`/`g` are R8 and drift every version — re-anchor on the in-method strings `com.disney.media.break.v1`, `X-COM-DISNEY-PAYLOAD`, `X-ASSET-LIST`. |

**Gaps:** Re-anchor the 26.16+ pause-ad seam. · No runtime log line. · LIVE: no user-flagged commercial-break timestamp yet, so passthrough is consistent-with, not proven. · LIVE: pcap a break to see whether an X-ASSET-LIST URI is fetched (decides client-side vs passthrough). · LIVE: resolve what sets the gates cub.p / cub.j.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Disney+ Android TV | `PauseAdStartedFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `                     return-void                 ` |
| Disney+ Android TV | `InsertionGetPointsFingerprint` | `(custom matcher)`.— | `Ljava/util/List` |  | passed to helper/list |
| Disney+ Android TV | `InsertionGetRangesFingerprint` | `(custom matcher)`.— | `Ljava/util/List` |  | passed to helper/list |
| Disney+ Android TV | `DmpInsertionGetPointsFingerprint` | `(custom matcher)`.— | `Ljava/util/List` |  | passed to helper/list |
| Disney+ Android TV | `DmpInsertionGetRangesFingerprint` | `(custom matcher)`.— | `Ljava/util/List` |  | passed to helper/list |
| Suppress Household Prompt _(opt-in)_ | `OutOfHouseholdCheckFingerprint` | `(custom matcher)`.— | `Ljava/lang/Object;` |  | addInstructions |

</details>

## espn

**Package** `com.espn.score_center` · **Targets** `6.14.0`, `6.11.1` · **Engine** Server-side stitching (SSAI) via manifest

| Layer | |
|---|---|
| Runtime | ESPN player (MediaPlayerViewModel) with passthrough SSAI on live. 6.14.0 drops the native MediaX libraries (`libjni_mediax_player.so`, `libnve_ffi.so`) and plays through media3 only. |
| Delivery | Live: passthrough SSAI, breaks marked by DateRanges in the manifest. VOD: client flag. |
| Code seam | Live: DateRanges × playhead → break detector. VOD: `isAdDisabled`. `ProgramData.eventId` feeds the scoreboard slate. |
| Patch action | Live: mask (animated slate + mute). VOD: ads disabled. |
| Patch evidence | Tag MORPHE-ESPN-SLATE (slate on/off, mute, scoreboard). |
| Device signature | _unknown_ |
| Drift history | onProgramData needs an R8 -keep or NoSuchMethodError bounces live games. 6.14.0 minifies the `com.disney.dmp` SDK (InterstitialManager is `td6`, SgaiPlaybackSession `ikc`, TimelineInfo `mxd`), while `com.espn.video.dmp` keeps its names. The patch finds the renamed classes by their log and `toString()` text (`MinifiedDmpNames.kt`) and passes the names to the slate helper; mute goes through `MediaPlayerIntent.SetMuted`. |

**Gaps:** Device signature not captured. · 6.14.0 (experimental): two live breaks masked and cleared on an onn 4K Plus on 2026-12-22, with mute confirmed at the audio mixer on the first. ESPN's own log prints `isAdDisabled:true`, but no on-demand video has been played and the scoreboard card is untested on this version.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Clone ESPN _(opt-in)_ | — | — | — |  |  |
| Disable auto-updates | — | — | — |  |  |
| ESPN Android TV | `InterstitialManagerInitFingerprint` | `(custom matcher)`.— | — |  |  `isAdDisabled` |
| ESPN live commercial-break slate | `PlayerActivityOnResumeFingerprint` | `(custom matcher)`.— | — |  | addInstructions `invoke-static { p0 }, Lajstrick81/morphe/extension/espn/ads/EspnAdBreakOverlayHelper;` |
| ESPN live commercial-break slate | `PlayerActivityOnPauseFingerprint` | `(custom matcher)`.— | — |  | addInstructions `invoke-static { p0 }, Lajstrick81/morphe/extension/espn/ads/EspnAdBreakOverlayHelper;` |
| ESPN live commercial-break slate | `SessionListenerOnEventFingerprint` | `(custom matcher)`.— | — |  | addInstructions `invoke-static { p1 }, Lajstrick81/morphe/extension/espn/ads/EspnAdBreakOverlayHelper;` |
| ESPN live commercial-break slate | `AttachSessionFingerprint` | `(custom matcher)`.— | — |  | addInstructions `invoke-static { p1 }, Lajstrick81/morphe/extension/espn/ads/EspnAdBreakOverlayHelper;` |
| ESPN live commercial-break slate | `ProgramDataAvailableFingerprint` | `(custom matcher)`.— | — |  | addInstructions `invoke-static { p0 }, Lajstrick81/morphe/extension/espn/ads/EspnAdBreakOverlayHelper;` |
| ESPN live commercial-break slate | `PlaylistRetrievedFingerprint` | `(custom matcher)`.`playlistRetrieved` | `V` |  | addInstructions `invoke-static { p2 }, Lajstrick81/morphe/extension/espn/ads/EspnAdBreakOverlayHelper;` |

Runtime evidence (tags `MORPHE-ESPN-SLATE`; first 12 of 51):

- D `registerActivity() — host container registered` — EspnAdBreakOverlayHelper.kt:222
- D `configureMinified(…)` — EspnAdBreakOverlayHelper.kt:245
- D `setSession(…)` — EspnAdBreakOverlayHelper.kt:286
- W `dump session failed: …` — EspnAdBreakOverlayHelper.kt:307
- W `getPlaybackSession failed: …` — EspnAdBreakOverlayHelper.kt:308
- W `dump playbackSession failed: …` — EspnAdBreakOverlayHelper.kt:310
- W `getDataSource failed: …` — EspnAdBreakOverlayHelper.kt:311
- W `dump dataSource failed: …` — EspnAdBreakOverlayHelper.kt:312
- D `META[…] …() = …` — EspnAdBreakOverlayHelper.kt:325
- W `getBreaks poll failed: …` — EspnAdBreakOverlayHelper.kt:361
- W `…() not found on …` — EspnAdBreakOverlayHelper.kt:369
- W `BreakInfo reflection failed: …` — EspnAdBreakOverlayHelper.kt:396

</details>

## f1tv

**Package** `com.formulaone.production` · **Targets** `3.0.49.4-SP166.4.1-release-R54.2-tv` · **Engine** unclassified

| Layer | |
|---|---|
| Runtime | _unknown_ |
| Delivery | _unknown_ |
| Code seam | _unknown_ |
| Patch action | _unknown_ |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Unlock UHD (4K) | `DoesDisplaySupportFingerprint` | `(custom matcher)`.— | `Z` |  |  `/RenderTargetConfig;` |
| Unlock UHD (4K) | `DeviceNeedsNoPostProcessFingerprint` | `(custom matcher)`.— | `Z` |  | addInstructions `                 const/4 v0, 0x0                 return v0             ` |
| Unlock UHD (4K) | `GetDefaultDisplaySizeFingerprint` | `(custom matcher)`.— | `Landroid/graphics/Point;` |  | addInstructions |
| Unlock UHD (4K) | `IsVideoQualityEnabledFingerprint` | `(custom matcher)`.— | `Z` |  | addInstructions `                 const/4 v0, 0x1                 return v0             ` |

</details>

## future

**Package** `com.future.moviesByFawesomeAndroidTV` · **Targets** `19.7`, `20.1` · **Engine** unclassified

| Layer | |
|---|---|
| Runtime | _unknown_ |
| Delivery | _unknown_ |
| Code seam | _unknown_ |
| Patch action | _unknown_ |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `PlayAdFingerprint` | `(custom matcher)`.— | `V` |  | addInstructionsWithLabels |
| Skip ads | `ShowBannerVastAdShowBannerAdFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Skip ads | `PlaybarShowPauseBugAdFingerprint` | `(custom matcher)`.— | `V` |  | apply `pauseBanneradbannerVastDto` |
| Disable update prompt | `CheckCurrentAppVersionFingerprint` | `(custom matcher)`.— | `V` |  | apply `Lcom/future/util/Utilities;->updateAlert(` |
| Disable update prompt | `SplashUpdateStateMethodFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `const/4 p1, 0x0` |

</details>

## hbomax

**Package** `com.wbd.hbomax` · **Targets** `7.14.0.69`, `7.9.0.61`, `7.7.0.78`, `7.5.0.73`, `7.2.0.41` · **Engine** Server-side stitching (SSAI) via manifest

| Layer | |
|---|---|
| Runtime | WBD/Discovery player (`com.discovery.player.*`). |
| Delivery | SSAI: ads stitched server-side; manifests from media.max.com / gmss / fwmrm (FreeWheel). |
| Code seam | Network origins (in-app block on media.max.com/gmss/fwmrm → clean `_fallback.mpd`) and the CDN-fallback coordinator (`isUsingAlternateCdn()` → true). |
| Patch action | Force the ad-free fallback manifest; Prefer Ad-Free Stream fixes the mid-roll 39999 fatal. |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | 7.5.12 package rename; 7.7.0.78 dynamic-register fix (P2). Household prompt = server-side ExtraMember wall (not bytecode-beatable). |

**Gaps:** Keep the opt-in origin-block OFF (fatals mid-roll). · Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| HBO Max - Disable Ads | `BoltNonLinearAdsRequestWriteSelfFingerprint` | `(custom matcher)`.— | — |  | addInstructions `return-void` |
| HBO Max - Disable Ads | `BoltDynamicAdFetcherInvokeSuspendFingerprint` | `(custom matcher)`.— | — |  | apply |
| HBO Max - Disable Ads | `SsaiInfoTimelineBuilderBuildAdBreaksFingerprint` | `(custom matcher)`.— | — |  | addInstructions `return-void` |
| HBO Max - Disable Ads | `SsaiInfoTimelineBuilderAccessorFingerprint` | `(custom matcher)`.— | — |  | addInstructions `return-void` |
| HBO Max - Disable Ads | `GenerateLiveTimelineEntriesForAdBreakFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| HBO Max - Disable Ads | `NowtilusEnabledFingerprint` | `(custom matcher)`.— | — |  | addInstructions `                 const/4 v0, 0x0                 return v0             ` |
| HBO Max - Block SSAI Ad Origins _(opt-in)_ | `DefaultHttpDataSourceOpenFingerprint` | `(custom matcher)`.— | `J` |  | addInstructions |
| HBO Max - Playback Speed _(opt-in)_ | `BeamApplicationOnCreateFingerprint` | `beam/BeamApplication`.`onCreate` | `V` |  | addInstructions `Could not find com.wbd.beam.BeamApplication.onCreate(). This patch ` |
| HBO Max - Playback Speed _(opt-in)_ | `ExoPlayerConstructorFingerprint` | `(custom matcher)`.`<init>` | `V` |  | instructions `No androidx.media3 ExoPlayer implementation found — HBO has ` |
| HBO Max - Playback Speed _(opt-in)_ | `TrackSelectorWrapperConstructorFingerprint` | `tracks/DefaultExoPlayerTrackSelectorWrapper`.`<init>` | `V` |  | instructions |
| HBO Max - Prefer Ad-Free Stream | `GetStreamInfoFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| HBO Max - Remove Ad Periods (keep 5.1) _(opt-in)_ | `GetStreamInfoFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| HBO Max - Remove Ad Periods (keep 5.1) _(opt-in)_ | `ExoPlayerDashManifestParserParseFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| HBO Max - Remove Ad Periods (keep 5.1) _(opt-in)_ | `CreateTimelineUseCaseInvokeFingerprint` | `(custom matcher)`.— | — |  | addInstructions |

Runtime evidence (tags `HboManifestFilter`, `HboStreamSelector`, `HboSpeed`; first 12 of 23):

- W `fallback prefetch failed: ` — HboManifestFilter.java:100
- I `decision for ` — HboManifestFilter.java:115
- I `session ` — HboManifestFilter.java:186
- I `playable has no fallback stream - nothing is filtered for it` — HboManifestFilter.java:192
- W `captureStreams failed: ` — HboManifestFilter.java:194
- I `timeline: no fallback bound to ` — HboManifestFilter.java:242
- I `hook order: timeline hook runs ` — HboManifestFilter.java:248
- I `timeline: using FALLBACK timeline (len=` — HboManifestFilter.java:284
- W `timelineStreamInfo failed: ` — HboManifestFilter.java:288
- W `read failed: ` — HboManifestFilter.java:317
- W `filter failed, passing manifest through: ` — HboManifestFilter.java:325
- I `manifest ` — HboManifestFilter.java:337

</details>

## joyn

**Package** `de.prosiebensat1digital.seventv` · **Targets** `6.5.2-ATV-605282491` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | Native Kotlin app (R8-obfuscated). Ads come from ProSiebenSat.1's own "Ads Wrapper" Ad SDK: a JS bundle in assets driven over a JS bridge (`AdSdkSender`/`AdSdkReceiver`). No Google IMA. |
| Delivery | Client-side: the Ad SDK instance is attached to the player when the player is built and drives the pre/mid-roll ad pods. The app has its own ad-free branch that logs "Ads are disabled; skipping Ad SDK setup on the player". |
| Code seam | The player setup method (6.5.2-ATV: `Lv30/e;->c()`) reads an "ads enabled" Boolean and either attaches the Ad SDK or takes the ads-disabled branch. Anchored by reference: the class holding the ads-disabled log string (R8-merged log lambda, 6.5.2: `Lr30/y;`), then the method that constructs it and calls `Boolean.booleanValue()`, then the last booleanValue + move-result before the first lambda construction. |
| Patch action | Replace that move-result with `const/4 vX, 0x0`, so the player always takes the app's own ads-disabled branch and the Ad SDK is never attached. Same seam as hxreborn's phone "Hide ads" patch. |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | 6.5.2-ATV-605282491 is the first target. hxreborn's phone patch fails on this TV build (#328): R8 merged the three log lambdas into one top-level switch class (no `$` suffix) and inlined the player factory into its caller. |

**Gaps:** Not device-verified: playback needs a Joyn account, and NordVPN on the test TV could not get a German IP. The patched app installs and reaches the home screen on an onn 4K Plus. · Expected device signature (unconfirmed): the app's own log line "Ads are disabled; skipping Ad SDK setup on the player" at playback start. · Unknown whether live channels carry server-stitched ads that the Ad SDK only tracks.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `AdsDisabledLogFingerprint` | `(custom matcher)`.— | — |  | instructions |
| Skip ads | `adSdkSetupFingerprint` | — | — |  | passed to helper/list |

</details>

## mediaset

**Package** `it.mediaset.infinitytv` · **Targets** `8.1.20`, `8.1.13` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | Thin native shell: WebView runs Mediaset's remote React TV app (static1.mediasetplay.mediaset.it/app/ctv-lng/androidtv/), media3 ExoPlayer driven over Media3JavascriptBridge. No ad SDK in Java. |
| Delivery | Client-side: per play request the web app gets advData (engine FREEWHEEL or IMA) and calls FreeWheel (*.fwmrm.net) or a Google VMAP tag (pubads.g.doubleclick.net, optionally via SpringServe); pause/welcome display ads from gampad/adx. Ad media then goes to the native player. |
| Code seam | Shell WebViewClient `shouldInterceptRequest` (BaseActivity$getClient$1) — every web-app request passes through it. |
| Patch action | Answer ad-decision hosts (fwmrm.net, doubleclick.net, springserve.com, 2mdn.net) with an empty 204 + CORS, so no ad is ever chosen. |
| Patch evidence | logcat tag MediasetAds: `blocked ad call: <host><path>`. |
| Device signature | _unknown_ |
| Drift history | Seam is the shell's own Java (unobfuscated); ad logic is remote JS and can change without an APK update. Fallback seam: remote config keys freewheel.skipAdsVod / freewheel.skipAdsLive. Field-verified on 8.1.13 and 8.1.20 (#217): VOD and live ad-free on a free account. |

**Gaps:** Device signature not captured (field test in Italy had no logcat).

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `ShouldInterceptRequestFingerprint` | `(custom matcher)`.`shouldInterceptRequest` | `Landroid/webkit/WebResourceResponse;` |  | apply |

Runtime evidence (tags `MediasetAds`; first 12 of 2):

- I `blocked ad call: ` — MediasetAdBlocker.java:60
- E `intercept failed; letting the request through` — MediasetAdBlocker.java:63

</details>

## mediasetspain

**Package** `tv.accedo.mitele_xdk` · **Targets** `8.1.20`, `8.1.19` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | From 8.x the same thin native shell as the Italian app (it.mediaset.mediasetplay.ctv, flavor androidtvEspProd): a WebView runs Mediaset's remote web app for the Spain tenant (static1.mediasetplay.mediaset.it/esp/app/ctv-lng/androidtv/, web app 2.4.12), media3 ExoPlayer driven over Media3JavascriptBridge. No ad SDK in Java. Not related to the phone app `com.mitelelite`. |
| Delivery | Client-side, set by the Spain remote config (static3 .../config/1_852575063955_web_ebd582910068c30a56e266.json): IMA VMAP from pubads.g.doubleclick.net/gampad/ads (optionally via tv.springserve.com), FreeWheel 7cf6f.v.fwmrm.net, launch ad via IMA (openAppIu /20370287687/ctvmitele/vid-pub/portada), pause ad via gampad/adx tagless. googleIMA.daiEnabled is true (Italy: false): DAI live streams come from Mediaset's playback check and are fetched by the native player, outside the WebView. |
| Code seam | Shell WebViewClient `shouldInterceptRequest` (BaseActivity$getClient$1), the same seam as the Italian patch. The Fire TV build adds a one-time storage-migration client (BaseActivity$startWebViewFlow$1); the fingerprint requires shouldOverrideUrlLoading, which only getClient$1 has. |
| Patch action | Shared MediasetAdBlocker answers ad-decision hosts (fwmrm.net, doubleclick.net, springserve.com, 2mdn.net) with an empty 204 + CORS, so no ad is chosen. A failed launch-ad call goes to the splash code's abort(), which continues into the app. |
| Patch evidence | logcat tag MediasetAds: `blocked ad call: <host><path>`. |
| Device signature | _unknown_ |
| Drift history | 8.1.19 (Android TV, versionCode 26071618) from a reporter's Xiaomi TV Box and 8.1.20 (Fire TV flavor firetvEspProd, versionCode 26072015, single APK, loads .../esp/app/ctv-lng/firetv/) from his Fire TV (#390). Both drift-check OK. Field test on 8.1.19 (v1.69.1, Xiaomi TV Box): no ads on demand; a pre-roll before live Telecinco (and Cuatro when signed in), gone after a reboot. History: a com.mitelelite phone patch (#393) was the wrong app and looped live channels; the native 2.15.1 TV patch (#394) was dropped because 2.15.1 no longer starts. Ad logic is remote JS and can change without an APK update; fallback seam: remote config keys (disableVideoAdv, disableOpenAppAdv). |

**Gaps:** Live pre-roll on Telecinco/Cuatro still seen on 8.1.19; most likely stitched into the DAI stream on the server (the native player only plays the URL it is given, no HLS interstitials or IMA in Java), not yet confirmed with logcat. · 8.1.20 (Fire TV) never installed or played on a device yet. · Joyn ads (abs-prd.s.joyn.de) are in the shared web bundle but need JoynAds.enabled, which Spain's remote config doesn't set; not blocked.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `ShouldInterceptRequestFingerprint` | `(custom matcher)`.`shouldInterceptRequest` | `Landroid/webkit/WebResourceResponse;` |  | apply |

</details>

## netflix

**Package** `com.netflix.ninja` · **Targets** `13.0.1 build 25028`, `13.2.1 build 27207`, `13.2.2 build 27250`, `13.2.2`, `13.2.3 build 27285` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | JS VM inside libnetflix.so (V8 13.2, 32-bit). |
| Delivery | Ad metadata is produced and consumed in the app's JavaScript layer. |
| Code seam | `getAdMetadata` in the JS bundle (wildcard MASTER re-anchor), plus the ad-kill script. |
| Patch action | Strip ad metadata so no ad is scheduled; household prompt handled separately (opt-in). |
| Patch evidence | `KILL` tag: `PATCH V3-ADV ... verify=OK` and `PATCH V3-MASTER ... verify=OK` per copy of the ad code, with `V3: copy n patched ...` for each extra copy (at launch or in the `V3 follow-up` sweep); after a wake, a released copy or a periodic check hit, `REARM #n: ...` ending in `ad kill re-applied` or `no unpatched ad code`; `REARM check ok: ...` heartbeat about every 30 min. |
| Device signature | _unknown_ |
| Drift history | Anchor drift on 13.0.1 (re-anchored at getAdMetadata); #166 re-minify drift fixed v1.36.0 (wildcard MASTER) and v1.37.1. #370: ads return in a long-lived clone process after the TV wakes (edits verified ~23 h earlier, no restart); #369: same pattern on an onn 4K Plus after ~41 h. REARM re-applies the edits after a wake gap, when the patched bytes vanish, or when a periodic read-only check (5 min; 15 min on Amazon) finds an unpatched copy. #370 (Dec 10): a pre-roll at the first title ~2.4 min after launch, after copy 1 was dropped and its replacement re-patched by REARM; most likely a further copy built after the launch passes stopped. Every copy found is now patched, every patched copy is watched, and a follow-up sweep (15 s; 30 s on Amazon) runs for 10 min after the kill lands and after each REARM window. Household prompt is a TIMING wall for string patches — needs a load-hook. |

**Gaps:** Pause ads: a second route that hook B missed (the DEPP pause page) is blocked by B-PAGE: one session on 13.2.3 (onn 4K Plus, 2026-12-25), and three launches and three standbys on 13.0.1 (Fire TV Cube, 2026-12-27) with no pause ad, so it likely explains #414. Not yet seen: a resume after a rebuild during standby. B and B-PAGE have separate flags and a capped retry for whichever is missing; since the release after 1.73.1 it also runs during a REARM window (host-tested only). · REARM and the follow-up sweep not yet device-verified; outside the follow-up windows, a rebuild while awake with the old copy intact is caught only at the next periodic check (up to 5 min, 15 on Amazon). · Device signature not captured. · 13.2.3 build 27285 already has the 13.2.5 protection layout (docs/analysis/netflix/2026-12_13.2.3-bringup.md): no Java CertCheck, libnetflix.so encrypted, and DexGuard string keys that use getPackageName().length() (50 sites; pinned to the stock length by StockPackageKeyPatch because the clone's name is longer). EXPERIMENTAL: the first clone crashed ~0.6 s after launch with a deliberate divide by zero in BugsnagContentProvider.onCreate. CleanTamperVerdictPatch answers the 42 check wrappers with a clean verdict (version-pinned constants); with it the clone launched on an onn 4K Plus (2026-12-22) and V3-ADV/V3-MASTER verified. Playback with ads and the household patch not yet checked. · 13.2.5 build 29005 is NOT a plain bump (static check 2026-12-19, docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md): the Java DexGuard CertCheck (literal "CertCheck failed, crash!!!") and DexGuard's Java reflection helper are gone, so Disable Netflix CertCheck can't match; the DexGuard native module remains (libc622.so, was liba304.so) and libnetflix.so is now encrypted (2 MB, no section headers, entropy 7.999), hiding RJni_SignatureCheck. Not a target until a re-signed 13.2.5 clone has run on a device. Unchanged: NetflixApplication.onCreate (now .locals 38), 16 relative component names, extractNativeLibs=false, base__abi. libgibbon bootstrap anchor at vaddr 0x3c6bf8b (pinned 0x3c70f31; scan fallback covers it). #385 -14 flag setter: one void (Context) method with nf_service_not_whitelisted_exception in 13.0.1, 13.2.2 27249 and 13.2.5; a patch prototype is held in experimental/netflix-minus14-patch/ until device-tested.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Clone Netflix | — | — | — |  |  |
| Suppress Household Prompt _(opt-in)_ | — | — | — |  |  |
| Minimize Network Fingerprint _(opt-in)_ | — | — | — |  |  |
| Disable Netflix CertCheck | `DexGuardCertCheckFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Suppress Netflix -14 dialog _(opt-in)_ | `NotWhitelistedFlagSetterFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Remove Netflix ads (bundle engine) | — | — | — |  |  |
| Remove Netflix ads (legacy engine) _(opt-in)_ | — | — | — |  |  |
| Remove Netflix ads (loader) | `NetflixApplicationOnCreateFingerprint` | `ninja/NetflixApplication`.`onCreate` | `V` |  | addInstructions `                 const-string v0, ` |

</details>

## paramount

**Package** `com.cbs.ott` · **Targets** `17.3.0`, `16.19.0`, `16.17.0`, `16.12.0`, `16.8.0` · **Engine** Google IMA / DAI client SDK

| Layer | |
|---|---|
| Runtime | AVIA player (com.paramount.android.avia) + Google IMA / DAI. |
| Delivery | VOD: client ad decision. Live: full-service IMA-DAI → one stitched stream (no CDN-fallback seam). |
| Code seam | VOD `shouldPlayAd()`; live: pod requests. |
| Patch action | VOD: shouldPlayAd → false. Live: pure slate-redirect (accepted ceiling — in-interceptor PTS alignment crashed weak hardware). |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | 16.17 ANR fixed in v1.19.0; fingerprints hardened for 16.19. 17.3.0 (experimental): all three seams unchanged; VOD device-verified 2026-11-12, pause/mid-roll/live not yet re-verified. |

**Gaps:** Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Paramount+ Android TV | `ShouldPlayAdFingerprint` | `(custom matcher)`.— | `Z` |  | addInstructions `                 const/4 v0, 0x0                 return v0             ` |
| Paramount+ Android TV | `PauseAdOverlayFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `                 return-void             ` |
| Paramount+ Android TV | `AviaNetworkInterceptorFingerprint` | `(custom matcher)`.— | `Lokhttp3/Response;` |  | addInstructions |

</details>

## peacock

**Package** `com.peacocktv.peacockandroid` · **Targets** `7.8.100`, `7.10.102`, `7.11.200` · **Engine** Server-side stitching (SSAI) via manifest

| Layer | |
|---|---|
| Runtime | Peacock player with WebView + XTV client + OkHttp networking. |
| Delivery | DAI manifests via WebView (`/dai/pub/` paths). |
| Code seam | Manifest URL (`/dai/pub/` → `/pub/`), XTV client setters, OkHttp builder. |
| Patch action | Swap to the ad-free manifest path; block ad hosts in OkHttp. |
| Patch evidence | Extension log lines (see generated section). |
| Device signature | _unknown_ |
| Drift history | 7.11.200 drops the FreeWheel DI module; Layer 8 now matches by field name and removes psfSgaiModule (PSF server-guided ad insertion) where there is no freewheelModule (#404). |

**Gaps:** Live not covered. · Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `MediaTailorProxyHostFingerprint` | `(custom matcher)`.— | `Ljava/lang/String;` |  | addInstructions `                 const-string v0, ` |
| Skip ads | `MediaTailorAdServiceMethodFingerprint` | `(custom matcher)`.— | `Ljava/lang/Object;` |  | addInstructions `                 const/4 v0, 0x0                 return-object v0             ` |
| Skip ads | `SsaiConfigurationProviderFingerprint` | `(custom matcher)`.— | `Lcom/sky/core/player/sdk/addon/SSAIConfigurationProvider;` |  | addInstructions `                 const/4 v0, 0x0                 return-object v0             ` |
| Skip ads | `HandleAdBreakStartedFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `                 return-void             ` |
| Skip ads | `FreewheelModuleSkipFingerprint` | `(custom matcher)`.— | — |  | apply |
| Skip ads | `GetOkHttpClientFingerprint` | `(custom matcher)`.— | `Lokhttp3/OkHttpClient;` |  | passed to helper/list |
| Skip ads | `XtvClientWrapFingerprint` | `(custom matcher)`.— | — |  | passed to helper/list |
| Skip ads | `XtvClientWrapTwoArgFingerprint` | `(custom matcher)`.— | — |  | passed to helper/list |
| Skip ads | `XtvClientWrapThreeArgFingerprint` | `(custom matcher)`.— | — |  | passed to helper/list |
| Skip ads | `NativeNetworkApiConstructorFingerprint` | `(custom matcher)`.— | — |  | passed to helper/list |
| Skip ads | `SdkRootOkHttpClientFingerprint` | — | — |  | passed to helper/list |
| Skip ads | `NewRelicInitFingerprint` | — | — |  | passed to helper/list |
| Clone Peacock _(opt-in)_ | — | — | — |  |  |
| Disable auto-updates | — | — | — |  |  |

Runtime evidence (tags `MORPHE-PCK-WV`; first 12 of 6):

- D `BLOCKED [` — PeacockWebViewHelper.java:239
- E `shouldInterceptRequest error: ` — PeacockWebViewHelper.java:244
- D `DAI clean manifest HTTP ` — PeacockWebViewHelper.java:318
- D `DAI->CLEAN manifest served (` — PeacockWebViewHelper.java:330
- E `DAI clean manifest fetch failed -> fall through: ` — PeacockWebViewHelper.java:337
- D `PeacockWebViewHelper.wrapClient() — Layer 7 active (randomized responses)` — PeacockWebViewHelper.java:347

</details>

## pluto

**Package** `tv.pluto.android` · **Targets** `5.66.0-leanback`, `17.6.0`, `17.3.0` · **Engine** Server-side stitching (SSAI) via manifest

| Layer | |
|---|---|
| Runtime | Paramount's AVIA player (AviaPlayer.startExoplayer) over media3/ExoPlayer; Pluto stitcher sessions. |
| Delivery | SSAI via Pluto's stitcher: VOD sessions carry ad breaks; live streams carry ID3 ad beacons. |
| Code seam | VOD: `StitcherSession.getAdBreaks()` + DASH ad-period strip (content-id rule + ad URL tokens) + beacon/pause/clickable-ad binders. Live: `ID3AdsBeaconTracker.consumeID3` as the break DETECTOR; the mute reads the ExoPlayer from the AviaPlayer captured at `AviaPlaybackController.<init>` and `AviaPlayer.startExoplayer`. |
| Patch action | VOD: remove ad breaks entirely. Live: mask the break (black cover + mute), lifted when the show returns. |
| Patch evidence | `muteStream: OK` + `muteExo: OK` + `showCover` + `live ad break -> mask ON (mode=BOTH)` ~0.1 s after the first beacon; `live ad break -> mask OFF (last ad ended (QUARTILE_END, no next ad))` ~1.2 s after the last ad's QUARTILE_END (6.5 s no-tick fallback remains) (tag MORPHE-PLUTO-SLATE). VOD (tag MORPHE-DASH-MF): `ad rule: content-id [<title id>]`, one `period i … AD(token) \| AD(not title) \| keep` line per period, then `STRIPPED N ad periods (M by content id), kept K content, newDurationMs=…` (should equal the title's true runtime). |
| Device signature | Live (2026-09-24 captures, 5.66.0): the app's OWN verbose log `V/ID3AdsBeaconTracker consumeID3: ID3Tag(creativeId=…, currentIndexSec=N, maximumIndexSec=30\|15, typeFlags=[…])` every ~5 s per ad; `START_OF_MEDIA` = ad start, `QUARTILE_END` = ad end, creativeId changes per ad, next ad starts 80–104 ms after the previous QUARTILE_END. A decoder re-init at each splice. NOT a signature: resolution changes — HLS adaptive bitrate switches 720/360 all the time without ads. |
| Drift history | #144 fixed (positive ad-detect + <40% guard); #147 resume fixed; #152 live mask shipped, mute fixed v1.35.1. #371: the 5.66 strip kept the ad formats first found on v17 (click-tracked clips, channel bumpers, reordered creative paths) because those fixes went to v17 only; v17's content-id rule and tokens ported to 5.66, and the slate's player mute now reads the ExoPlayer afresh each tick (the cached handle could be stale). |

**Gaps:** #371 fixes not yet device-verified on 5.66 (no leanback test device): confirm the 5.66 period ids have the `<asset id>-<timestamp>` shape (`ad rule: content-id`), that the stripped runtime matches the film, and that `muteExo` silences the ad with `slate_stream_mute_off` set. · Fire TV (#300, 2026-12-18 field report, Fire TV Cube, Fire OS 7.7.1.8): builds patched from the Google Play Android TV APK (17.3.0 with Skip ads (v17); 17.4.0 even without it) never saved a resume point, while the Amazon Appstore build (17.6.0, versionCode 520001075) with the same hooks saves and resumes past removed mid-rolls. Skip ads (v17) lists 17.6.0 as experimental since 2026-12-29: all four hooks confirmed in the patched dex of the Google Play split build, no code changes. Still needed: a device test on that build, and the same hook check on the Amazon APK. Unknown whether the unpatched Play build also fails on Fire OS.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Mask live ad breaks (black screen + mute) | `Id3ConsumeFingerprint` | `adsbeacontracker/ID3AdsBeaconTracker`.`consumeID3` | `V` |  |  |
| Mask live ad breaks (black screen + mute) | `LeanbackHostOnCreateFingerprint` | `main/LeanbackMainHostActivity`.`onCreate` | `V` |  | addInstructions `invoke-static { p0 }, Lajstrick81/morphe/extension/pluto/ads/PlutoLiveSlateHelper;` |
| Mask live ad breaks (black screen + mute) | `LeanbackHostOnDestroyFingerprint` | `main/LeanbackMainHostActivity`.`onDestroy` | `V` |  | addInstructions `invoke-static { p0 }, Lajstrick81/morphe/extension/pluto/ads/PlutoLiveSlateHelper;` |
| Mask live ad breaks (black screen + mute) | `AviaControllerInitFingerprint` | `avia/AviaPlaybackController`.`<init>` | `V` |  | addInstructions `invoke-static { p1 }, Lajstrick81/morphe/extension/pluto/ads/PlutoLiveSlateHelper;` |
| Mask live ad breaks (black screen + mute) | `AviaStartExoplayerFingerprint` | `core/AviaPlayer`.`startExoplayer` | `V` |  | addInstructions `invoke-static/range { p0 .. p0 }, Lajstrick81/morphe/extension/pluto/ads/PlutoLiveSlateHelper;` |
| Skip ads | `BeaconTrackerFireFingerprint` | `adsbeaconstracking/BeaconTracker`.`fire` | `V` | `adEventName` `urls` | addInstructions `return-void` |
| Skip ads | `PauseAdsShowFingerprint` | `binder/PauseAdsImageBinder`.`showPauseAdImageAfterInactivity` | `V` |  | addInstructions `return-void` |
| Skip ads | `ClickableAdsBindFingerprint` | `clickableads/ClickableAdsBinder$Companion`.`bind` | `Lio/reactivex/disposables/Disposable;` |  | addInstructions |
| Skip ads | `StitcherSessionGetAdBreaksFingerprint` | `data/StitcherSession`.`getAdBreaks` | `Ljava/util/List;` |  | addInstructions |
| Skip ads | `DashManifestParserParseFingerprint` | `manifest/DashManifestParser`.`parse` | `Landroidx/media3/exoplayer/dash/manifest/DashManifest;` |  | apply `skipAdsPatch Hook 5: no return-object in parse()` |
| Skip ads | `AviaStartExoplayerFingerprint` | `core/AviaPlayer`.`startExoplayer` | `V` |  | apply |
| Skip ads (v17) | `AviaDashParserParseFingerprint` | `(custom matcher)`.— | — |  | apply |
| Skip ads (v17) | `ImaPauseAdDisplayFingerprint` | — | — |  | addInstructions `return-void` |
| Clone Pluto TV _(opt-in)_ | — | — | — |  |  |
| Override certificate pinning _(opt-in)_ | — | — | — |  |  |
| Disable auto-updates | — | — | — |  |  |

Runtime evidence (tags `MORPHE-DASH-MF`, `MORPHE-PLUTO-SLATE`, `MORPHE-PLUTO-MPD`; first 12 of 31):

- I `content-id rule off: title ids ` — PlutoDashManifestProbe.java:211
- I `dynamic (live) manifest -> untouched, periods=` — PlutoDashManifestProbe.java:266
- I `ad rule: ` — PlutoDashManifestProbe.java:274
- W `no content periods kept (of ` — PlutoDashManifestProbe.java:311
- W `GUARD tripped: kept ` — PlutoDashManifestProbe.java:321
- I `STRIPPED ` — PlutoDashManifestProbe.java:351
- E `strip failed -> original manifest (playback unaffected): ` — PlutoDashManifestProbe.java:355
- I `resume remap (#147): original=` — PlutoDashManifestProbe.java:428
- E `resume remap failed -> original position (resume unaffected): ` — PlutoDashManifestProbe.java:432
- D `setAviaPlayer(…)` — PlutoLiveSlateHelper.kt:110
- I `player started: …@…` — PlutoLiveSlateHelper.kt:121
- D `registerActivity(…)` — PlutoLiveSlateHelper.kt:133

</details>

## primevideo

**Package** `com.amazon.amazonvideo.livingroom` · **Targets** `6.23.23+v15.5.0.70-armv7a`, `6.24.7+v16.0.0.332-allAbis`, `6.24.13+v16.0.1.93-allAbis`, `6.24.15+v16.0.1.422-allAbis` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | libignite = WAMR AoT WASM runtime; player/timeline in QuickJS. v16 (6.24.x) removed the Java ad surface but left libignite's memcpy/memmove import slots unchanged, so the native GOT strip is still reachable there; it had never loaded on v16 because the loader fingerprint pinned accessFlags=[PUBLIC] against a `public final` onCreate (fixed 2026-11-07, device verification still pending). The Megablast Rust ad client is a DOWNLOADED .so.br blob, updatable server-side. |
| Delivery | Client-stitched: the app fetches an ad schedule (regolith / SGAI `getVideoAds` response, intraTitlePlaylist) and stitches ad pods into playback itself. |
| Code seam | The regolith ad-playlist response inside libignite — intercepted by a native GOT/PLT hook (memcpy) and emptied; intraTitlePlaylist PATH1 skipped. |
| Patch action | Empty the ad playlist before the player sees it → the break is never scheduled. |
| Patch evidence | `[rego] emptied playlist (~N ad(s), interior X bytes blanked)` + `PVKILL path=tv ads=N` at the moment each pod is fetched (2026-09-24 live: 1 pre-roll, 4 + 3 mid-roll ads emptied). v16 mid-roll kill: `inline: chapteringAdBreak parser located at +0x… (strings=… refs=…)` then `inline: chapteringAdBreak parser neutralized @… (…, located by scan)`; a working v16 session can otherwise be silent, since no break is requested. |
| Device signature | When an ad DOES play (6.24.7 capture): decoder reconfigure (`Discard frames from previous generation`, `VideoResolutionChange`) + crop switch (title-specific, e.g. letterbox 960 → ad 1080) + ~27 `I/f Successfully uploaded metrics` in ~2 s from the app process. With the patch working: none of these at the marker, 0 metrics uploads. |
| Drift history | v16 loader never fired because onCreate became `public final` vs an exact accessFlags match; the recorded fix (drop accessFlags) sat unapplied for weeks while docs blamed the v16 native move instead, so APPLY recorded drift fixes, don't just record them. Applied 2026-11-07; 6.24.7 device-confirmed and promoted to stable 2026-11-23; 6.24.13 still experimental, device verification pending. High-ad-region mid-roll truncation (#120) fixed in v1.37.4. #352 (Italy, Fire TV 4K Max, 6.24.7, 2026-12-01): a truncated mid-roll whose FIRST ad was the cut-off tail left one media-less ad (counters rego_trunc=1 rego_trunc_salv=1 rego_split=0) and the player failed PlaybackWaitingTimeout / InsufficientInMemoryBuffer after ~45 s; the #260 split refused for lack of a blanked gap, so split_off_first_tail now borrows the room from the tail's own blanked media.urls (`PVKILL path=tv-split-first`), device confirmation pending. 2026-12-11: 6.24.15+v16.0.1.422 added experimental (loader anchor OK, import slots intact, libignite 18.10 MB v7a). The v16 chapteringAdBreak mid-roll kill had been pinned to 6.24.7 v7a's address (0xdc00c0), so 6.24.13/6.24.15 skipped it with a prologue mismatch and arm64 never had it; it now locates the parser by shape on both ABIs (6.24.15: v7a 0xf2dc3c, arm64 0x134e4e8), device test pending. |

**Gaps:** Pause-screen ads on v16 (#352, reported on 6.24.7): GetVodPlaybackResources can carry pauseAdsResolutionUrl (/getAds?...format=PAUSE_ADS_STATIC on regolith), seen in a PC capture on 2026-06-26 but not yet on a TV. v15.5 refuses that host in Java; v16 has no such hook. Candidate: hide the key at the libignite memcpy seam, same length. Needs a device test. · Timeline-action native symbols unresolved (Native_StartTimelineAction not in NativeSymbol table). · Live events (#381), answered 2026-12-11 (NBA, coffey, 6.24.15): breaks are stitched into the Sye feed (one UDP flow), so the chapteringAdBreak kill doesn't reach them (kill active, every break played). Device signature: decoder frame duration 16.7 -> 33.3 ms (60 -> 30 fps) at each ad start and back at the end, 7/7 breaks. Mask, not removal: opt-in experimental "Prime Video live commercial-break slate" reads frame cadence in media3 MediaCodecVideoRenderer.processOutputBuffer and mutes via MediaPipelineBackendEngine.setProperty("audioVolume"). Patch evidence: MORPHE-PV-SLATE `cadence armed`, `PVLIVE break=on` / `break=off`, `slate shown mode=...`. Run during live games since 2026-12-13 (forumaster on AFTKA, pixel8323 on a TiVo Stream 4K): it covers the breaks, but some still end with trailing ads after the slate clears; being tuned in #381.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `SetAdPlaybackStatesMedia3Fingerprint` | `ads/ServerSideAdInsertionMediaSource`.`setAdPlaybackStates` | `V` |  | addInstructions |
| Skip ads | `SetAdPlaybackStatesExo2Fingerprint` | `ads/ServerSideAdInsertionMediaSource`.`setAdPlaybackStates` | `V` |  | addInstructions |
| Skip ads | `MetricsTransporterTransmitFingerprint` | `transport/MetricsTransporter`.`transmit` | `Lcom/amazon/minerva/client/thirdparty/transport/UploadResult;` |  | addInstructions `SUCCESS` |
| Skip ads | `BasicNetworkPerformRequestFingerprint` | `toolbox/BasicNetwork`.`performRequest` | `Lcom/android/volley/NetworkResponse;` |  | addInstructions |
| Prime Video live commercial-break slate _(opt-in)_ | `MainActivityOnStartFingerprint` | `ignitionshared/MainActivity`.`onStart` | `V` |  | addInstructions `invoke-static/range { p0 .. p0 }, $HELPER->registerActivity(Landroid/app/Activity;)V` |
| Prime Video live commercial-break slate _(opt-in)_ | `MainActivityOnStopFingerprint` | `ignitionshared/MainActivity`.`onStop` | `V` |  | addInstructions `invoke-static/range { p0 .. p0 }, $HELPER->unregisterActivity(Landroid/app/Activity;)V` |
| Prime Video live commercial-break slate _(opt-in)_ | `EngineInitFingerprint` | `(custom matcher)`.`init` | `I` |  | addInstructions `invoke-static/range { p0 .. p0 }, $HELPER->onEngine(Ljava/lang/Object;)V` |
| Prime Video live commercial-break slate _(opt-in)_ | `EngineSetPropertyFingerprint` | `(custom matcher)`.`setProperty` | `I` |  | addInstructions `,         )         EngineShutdownFingerprint.methodOrNull?.addInstructions(             0, ` |
| Prime Video live commercial-break slate _(opt-in)_ | `EngineShutdownFingerprint` | `(custom matcher)`.`shutdown` | `I` |  | addInstructions `invoke-static/range { p0 .. p0 }, $HELPER->onEngineGone(Ljava/lang/Object;)V` |
| Prime Video live commercial-break slate _(opt-in)_ | `EngineDestroyFingerprint` | `(custom matcher)`.`destroy` | `I` |  | addInstructions `invoke-static/range { p0 .. p0 }, $HELPER->onEngineGone(Ljava/lang/Object;)V` |
| Prime Video live commercial-break slate _(opt-in)_ | `VideoProcessOutputBufferFingerprint` | `(custom matcher)`.— | `Z` | `dropVideoBuffer` | addInstructions `invoke-static/range { p10 .. p11 }, $HELPER->onFrame(J)V` |
| Clone Prime Video _(opt-in)_ | — | — | — |  |  |
| Prime Video extension | — | — | — |  |  |
| Override certificate pinning _(opt-in)_ | — | — | — |  |  |
| Disable auto-updates | — | — | — |  |  |
| Bundle native ad-strip hook | — | — | — |  |  |
| Load native ad-strip hook | `ApplicationOnCreateFingerprint` | `primevideo/PrimeVideoApplication`.`onCreate` | `V` |  | addInstructions |

Runtime evidence (tags `SkipAdsPatch`, `MORPHE-PV-SLATE`, `PVNativeHook`; first 12 of 94):

- I `skipAllMedia3AdGroups: entries=` — SkipAdsPatch.java:99
- E `skipAllMedia3AdGroups failed` — SkipAdsPatch.java:103
- I `skipAllExo2AdGroups: entries=` — SkipAdsPatch.java:131
- E `skipAllExo2AdGroups failed` — SkipAdsPatch.java:135
- I `enforceAdBlock: blocking getVideoAds (ad decisioning)` — SkipAdsPatch.java:170
- I `enforceAdBlock: blocking ` — SkipAdsPatch.java:218
- I `registered … (onHold=… ms)` — PrimeVideoLiveSlateHelper.kt:178
- I `preview: showing slate for … s` — PrimeVideoLiveSlateHelper.kt:181
- I `engine captured (…@…)` — PrimeVideoLiveSlateHelper.kt:205
- W `onFrame failed: …` — PrimeVideoLiveSlateHelper.kt:241
- I `splice: stream clock jumped back … ms` — PrimeVideoLiveSlateHelper.kt:264
- I `cadence armed: ${if (fam == 0) ` — PrimeVideoLiveSlateHelper.kt:286

</details>

## raiplay

**Package** `it.rainet.androidtv` · **Targets** `5.0.1`, `5.0.0` · **Engine** unclassified

| Layer | |
|---|---|
| Runtime | _unknown_ |
| Delivery | _unknown_ |
| Code seam | _unknown_ |
| Patch action | _unknown_ |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `ParseAdContextFingerprint` | `(custom matcher)`.— | `Lit/rai/raiplay/androidtv/nativeplayer/SmartclipAdContext;` |  | addInstructions `                 const/4 v0, 0x0                 return-object v0             ` |
| Enable WebView debugging _(opt-in)_ | `RaiPlayApplicationOnCreateFingerprint` | `androidtv/RaiPlayTvApp`.`onCreate` | `V` |  | addInstructions |
| Fix live HLS variant 404 | `NativePlaybackRequestInitFingerprint` | `nativeplayer/NativePlaybackRequest`.`<init>` | `V` |  | addInstructions `                 const-string v0, ` |

</details>

## rte

**Package** `com.twentyfouri.tvbridge.rte` · **Targets** `3.160.3` · **Engine** Google IMA / DAI client SDK

| Layer | |
|---|---|
| Runtime | 24i player on media3 + IMA (VOD). |
| Delivery | Client-side IMA VOD ads. |
| Code seam | Cue-points `long[]` (Hook3) and `AdsManager.start`. |
| Patch action | Empty cue points; neuter AdsManager.start. ⚠️ Neutering onAdsManagerLoaded HANGS. |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

**Gaps:** No runtime log line. · Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `ClientAdsManagerStartFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Skip ads | `ClientAdEventHandlerFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Skip ads | `CuePointsToTimesFingerprint` | `(custom matcher)`.— | `[J` |  | addInstructions `                 const/4 v0, 0x0                 new-array v0, v0, [J                 return-object v0             ` |

</details>

## tubi

**Package** `com.tubitv` · **Targets** `10.49.5000`, `10.40.5000` · **Engine** Google IMA / DAI client SDK

| Layer | |
|---|---|
| Runtime | Fox IMA-DAI SDK. |
| Delivery | Client-side ad decisions through the Fox SDK. |
| Code seam | SDK ad hooks 1/2/3/5/6 (per-version R8 class renames); Hook 11 empties the cue-point array the AdsPlayDelegate turns into a media3 AdPlaybackState, so mid-roll slots no longer split the content period (#405). |
| Patch action | Skip ads at the SDK boundary. |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | R8 renames classes each version → per-version re-pin map (10.36.5000 shipped 2026-09-29: ImagePauseAds l→m, TvWebFragment client Po→Ap, Rainmaker sf→Sf, NetworkResponse Mm/d→qn/d). 10.49.5000 (experimental, 2026-12-29): obfuscated classes moved to the root package and Kotlin check strings were removed, so six hooks lost their anchor; they now fall back to matching by shape (FingerprintsByShape.kt). Pause ads gained a rotating mode; both kinds are stopped at the shared fetch in ImagePauseAds. Block analytics had silently lost its WebView layer on this build. |

**Gaps:** No runtime log line. · Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `FoxImaAdEventListenerFingerprint` | `listeners/FoxImaAdListeners`.`adEventListener_delegate$lambda$10$lambda$9` | — |  | addInstructions `return-void` |
| Skip ads | `FoxImaAdEventListenerByShapeFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Skip ads | `FoxImaAdsLoadedListenerFingerprint` | `listeners/FoxImaAdListeners`.`adsLoadedListener_delegate$lambda$4$lambda$3` | — |  | addInstructions `return-void` |
| Skip ads | `FoxImaAdsLoadedListenerByShapeFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Skip ads | `FoxPlayerClearVodAdsFingerprint` | `player/FoxPlayer`.`clearVodAds` | — |  | addInstructions `return-void` |
| Skip ads | `TubiPauseAdsFingerprint` | `pauseads/ImagePauseAds`.`n` | `V` |  | addInstructions `return-void` |
| Skip ads | `TubiPauseAdFetchFingerprint` | `pauseads/ImagePauseAds`.— | `Ljava/lang/Object;` |  | addInstructions `                     const/4 v0, 0x0                     return-object v0                 ` |
| Skip ads | `FoxImaVodStreamRequestFingerprint` | `loaders/FoxImaStreamIdLoader`.`requestVODDAIUrl` | `V` |  | addInstructions `                 const-string v0, ` |
| Skip ads | `FoxImaLiveStreamRequestFingerprint` | `loaders/FoxImaStreamIdLoader`.`requestImaStreamId` | `V` |  | addInstructions `                 const-string v0, ` |
| Skip ads | `TubiWebClientInterceptFingerprint` | `Fp/C$c`.`shouldInterceptRequest` | `Landroid/webkit/WebResourceResponse;` |  | addInstructionsWithLabels |
| Skip ads | `TubiWebClientInterceptByShapeFingerprint` | `(custom matcher)`.— | `Landroid/webkit/WebResourceResponse;` |  | addInstructionsWithLabels |
| Skip ads | `TubiWebClientPageFinishedFingerprint` | `Fp/C$c`.`onPageFinished` | `V` |  | addInstructions `                 const-string v0, ` |
| Skip ads | `TubiWebClientPageFinishedByShapeFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `                 const-string v0, ` |
| Skip ads | `QfcSuspendGetAdBreaksFingerprint` | `Of/c`.`suspendGetAdBreaks` | `Ljava/lang/Object;` |  |  |
| Skip ads | `RainmakerAdBreaksFetchFingerprint` | `(custom matcher)`.— | `Ljava/lang/Object;` |  |  `LBn/d${` |
| Skip ads | `TubiPauseAdsManagerShowImageFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `return-void` |
| Skip ads | `TubiCuePointsAdPlaybackStateFingerprint` | `(custom matcher)`.— | — |  | addInstructions `                 const/4 p3, 0x0                 new-array p3, p3, [J             ` |
| Skip ads | `TubiCuePointsByShapeFingerprint` | `(custom matcher)`.— | — |  | addInstructions `                 const/4 p3, 0x0                 new-array p3, p3, [J             ` |
| Block analytics & tracking _(opt-in)_ | `AdjustInitSdkFingerprint` | `sdk/Adjust`.`initSdk` | `V` |  | addInstructions `return-void` |
| Block analytics & tracking _(opt-in)_ | `AdjustOnCreateFingerprint` | `sdk/Adjust`.`onCreate` | `V` |  | addInstructions `return-void` |
| Block analytics & tracking _(opt-in)_ | `OkHttpClientInitFingerprint` | `okhttp3/OkHttpClient`.`<init>` | `V` |  | addInstructions `invoke-static { p1 }, $EXTENSION->install(Lokhttp3/OkHttpClient\$Builder;)V` |
| Block analytics & tracking _(opt-in)_ | `TubiWebClientInterceptFingerprint` | `Fp/C$c`.`shouldInterceptRequest` | `Landroid/webkit/WebResourceResponse;` |  | addInstructionsWithLabels |
| Block analytics & tracking _(opt-in)_ | `TubiWebClientInterceptByShapeFingerprint` | `(custom matcher)`.— | `Landroid/webkit/WebResourceResponse;` |  | addInstructionsWithLabels |

Runtime evidence (tags `MORPHE-TUBI-PRIVACY`; first 12 of 2):

- I `blocked ` — TrackerBlocker.java:106
- W `install failed: ` — TrackerBlocker.java:130

</details>

## tvunplugged

**Package** `com.google.android.youtube.tvunplugged` · **Targets** `3.83.01` · **Engine** Server-side stitching (SSAI) via manifest

| Layer | |
|---|---|
| Runtime | YouTube TV (com.google.android.youtube.tvunplugged) on Starboard Cobalt: the UI is a web app drawn with GL into a surface Cobalt takes from the activity window; media goes through Cobalt's Java MediaCodecBridge / AudioTrackBridge. |
| Delivery | Live: Google DAI stitched server-side into the same stream as the channel. Ads arrive conformed to the channel's encode (same 59.94 fps cadence, same 5.1 Dolby audio, one decoder session), so nothing client-side removes them. |
| Code seam | Mask only. CobaltActivity.onCreate (attach overlay), AudioTrackBridge.write (mute), androidx activity base dispatchKeyEvent (remote keys). |
| Patch action | Mask: own SurfaceView on top (zOrderOnTop) playing bundled 4K HEVC loops via MediaCodec without flushing at the loop point, channel PCM zero-filled while up. Manual (hold OK); setBreakActive(boolean) is the entry point for a future trigger. |
| Patch evidence | Tag MorpheYttvSlate: `attached: N slate scene(s)`, `slate shown: <scene>`, `slate first frame after N ms`, `slate hidden`. |
| Device signature | _unknown_ |
| Drift history | dispatchKeyEvent is found through GameActivity's superclass (R8-renamed `Len;` on 3.83.01) and has `.locals 0`, so the hook uses p-registers only. Injected invokes use /range: the p-registers sit above v15 in the large Cobalt methods. |

**Gaps:** No automatic break trigger. Ruled out 2026-12-13 on coffey: video frame rate, exact frame timing (identical 16685.62 us mean across game and ads) and audio format/decoder restarts. See docs/analysis/tvunplugged/live-break-trigger-2026-12-13.md. · Device signature of a stitched ad not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Live ad-break slate _(opt-in)_ | — | — | — |  |  |

Runtime evidence (tags `MorpheYttvSlate`; first 12 of 14):

- W `slate clip has no video track` — LoopPlayer.java:209
- I `slate hold clip headers sent in-stream` — LoopPlayer.java:274
- I `slate first frame after ` — LoopPlayer.java:318
- W `slate ` — LoopPlayer.java:378
- W `scene tiles failed to open` — ScenePicker.java:187
- I `scene tiles open` — ScenePicker.java:193
- W `no thumbnail for ` — ScenePicker.java:297
- W `no slate clips in assets/` — SlateController.java:269
- I `attached: ` — SlateController.java:308
- I `slate shown: ` — SlateController.java:381
- I `slate hidden` — SlateController.java:393
- I `slate scene: ` — SlateController.java:413

</details>

## twitchatv

**Package** `tv.twitch.android.app` · **Targets** `13.0.0.2` · **Engine** Proprietary native / JS ad engine

| Layer | |
|---|---|
| Runtime | Starshot WebView player (Android TV build only). |
| Delivery | HLS with server-inserted ad segments + X-TV-TWITCH-AD-* signal tags; native IVS pre-roll. |
| Code seam | WebView `shouldInterceptRequest` on playlists/segments. |
| Patch action | Blank-substitute ad segments with PTS smoothing (the client ceiling; zero-ads blocked by native pre-roll). |
| Patch evidence | Extension log lines (see generated section). |
| Device signature | _unknown_ |
| Drift history | v9.0.0 is a native ExoPlayer build that predates Starshot → incompatible (#164). |

**Gaps:** Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Block TV ads | `SetWebViewClientFingerprint` | `app/StarshotActivity`.— | — |  | apply `->setWebViewClient(` |
| Playback speed controls _(opt-in)_ | `SetWebViewClientFingerprint` | `app/StarshotActivity`.— | — |  | addInstructions `invoke-static {}, $EXTENSION_CLASS->setSpeedEnabled()V` |
| Playback speed controls _(opt-in)_ | `StarshotKeyFingerprint` | `app/StarshotActivity`.— | — |  |  |

Runtime evidence (tags `MORPHE-TW-ATV-WV`; first 12 of 22):

- D `wrapClient — Twitch ATV HLS scrubber active` — TwitchAtvWebViewHelper.java:123
- E `playback-fix injection failed` — TwitchAtvWebViewHelper.java:142
- I `playback speed controls enabled` — TwitchAtvWebViewHelper.java:232
- I `WebView debugging enabled via morphe_webview_debug` — TwitchAtvWebViewHelper.java:249
- W `could not read morphe_webview_debug` — TwitchAtvWebViewHelper.java:252
- E `speed toggle injection failed` — TwitchAtvWebViewHelper.java:259
- W `no activity for key interceptor; WebView listener only` — TwitchAtvWebViewHelper.java:278
- I `window key interceptor installed on ` — TwitchAtvWebViewHelper.java:286
- E `window key interceptor failed` — TwitchAtvWebViewHelper.java:288
- E `speed key handling failed` — TwitchAtvWebViewHelper.java:511
- I `blue key: swallowing key-up` — TwitchAtvWebViewHelper.java:529
- I `blue key: closing speed menu` — TwitchAtvWebViewHelper.java:537

</details>

## vix

**Package** `com.univision.prendetv` · **Targets** `4.46.0_tv`, `4.47.2_tv`, `4.50.1_tv`, `4.51.0_tv`, `4.52.0_tv` · **Engine** Google IMA / DAI client SDK

| Layer | |
|---|---|
| Runtime | IMA DAI pod serving (baked SSAI). |
| Delivery | Server-stitched pods via IMA DAI. |
| Code seam | Cue-empty (+ clone build). |
| Patch action | Empty cues; clone to avoid keystore mismatch. |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | Device's ViX key ≠ CLI key → uninstall or clone. |

**Gaps:** Parked; cue-empty built but unverified. · Device signature not captured.

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `InterstitialsDataGetBreaksFingerprint` | `(custom matcher)`.— | `Ljava/util/List;` |  | addInstructions |
| Skip ads | `DashManifestParseFingerprint` | `(custom matcher)`.— | — |  | addInstructions |
| Skip ads | `InnovidStartAdFingerprint` | `innovid/InnovidHelper`.— | `V` |  | addInstructions `                 return-void             ` |
| Log player URLs (debug) _(opt-in)_ | — | — | — |  |  |
| Override certificate pinning | — | — | — |  |  |

Runtime evidence (tags `VixAdFilter`; first 12 of 1):

- W `manifest left unchanged: ` — AdPeriodFilter.java:76

</details>

## xumo

**Package** `com.xumo.xumo.tv` · **Targets** `4.9.147` · **Engine** unclassified

| Layer | |
|---|---|
| Runtime | _unknown_ |
| Delivery | _unknown_ |
| Code seam | _unknown_ |
| Patch action | _unknown_ |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | `ExoPlayerPlayAmsOrImaAdFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions `Could not find ExoPlayerManager.playAmsOrImaAd(PlayAms). This patch ` |
| Skip ads | `TifPlayAmsOrImaAdFingerprint` | `(custom matcher)`.— | `V` |  | addInstructions |

</details>

## youtubetv

**Package** `com.google.android.youtube.tv` · **Targets** `7.31.300`, `7.05.301` · **Engine** unclassified

| Layer | |
|---|---|
| Runtime | _unknown_ |
| Delivery | _unknown_ |
| Code seam | _unknown_ |
| Patch action | _unknown_ |
| Patch evidence | _unknown_ |
| Device signature | _unknown_ |
| Drift history | _unknown_ |

<details><summary>Patches and fingerprints (generated)</summary>

| Patch | Fingerprint | Class / method | Returns | Strings | Action |
|---|---|---|---|---|---|
| Skip ads | — | — | — |  |  |
| Clone YouTube (Android TV) | — | — | — |  |  |
| Client context hook | `automotiveCheckFingerprint` | — | — |  | addInstructions `                 const/4 v0, 0x1                 return v0             ` |
| GmsCore support | `GooglePlayUtilityFingerprint` | `(custom matcher)`.— | `I` | `MetadataValueReader` `This should never happen.` `com.google.android.gms` |  `GMS availability method (Context, int) not found — the bundled Play services ` |
| GmsCore support | `ServiceCheckFingerprint` | `(custom matcher)`.— | `V` |  |  `GooglePlayServicesNotAvailable throw not found — re-verify the fingerprint` |
| GmsCore support | `PrimeMethodFingerprint` | `(custom matcher)`.— | `Z` | `com.android.vending` `com.google.android.GoogleCamera` |  `Primes package allowlist method not found — re-verify the fingerprint` |
| GmsCore support | `CobaltActivityOnCreateFingerprint` | `coat/CobaltActivity`.`onCreate` | `V` |  |  `CobaltActivity.onCreate(Bundle) not found — re-verify the fingerprint` |

Runtime evidence (tags `MorpheYTTV`; first 12 of 4):

- D `scripts injected (` — TvScripts.java:42
- W `native pointer field not found` — TvScripts.java:65
- W `evaluateJavaScript native not found` — TvScripts.java:73
- W `script injection failed` — TvScripts.java:80

</details>
