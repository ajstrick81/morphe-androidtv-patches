# Mediaset Infinity España TV (`tv.accedo.mitele_xdk`): recon notes

## 8.1.19 (current target)

Issue [#390](https://github.com/ajstrick81/morphe-androidtv-patches/issues/390), 2026-12-16. Static analysis only. The APK (base + `config.armeabi_v7a`, `config.es`, `config.xhdpi`) was pulled with adb by the reporter from his Xiaomi TV Box (Play Store build).

| Source | Version (code) | minSdk / target | Splits |
|---|---|---|---|
| Reporter's TV (adb pull) | 8.1.19 (26071618) | 21 / 35 | base, `config.armeabi_v7a`, `config.es`, `config.xhdpi` |

**The app was rebuilt.** 8.x is no longer the native "MiTele" app described below. It is the same shell as the Italian Mediaset Infinity Android TV app (`it.mediaset.infinitytv`), built as the `androidtvEspProd` flavor:

- `MainActivity` is `it.mediaset.mediasetplay.ctv.MainActivity` (`FlavourMainActivity` logs "load AndroidTV FlavourMainActivity"). `BaseActivity` hosts a WebView; `BaseActivity$getClient$1` is the only `WebViewClient` in the `ctv` package and has the same `shouldInterceptRequest` as Italy's.
- Native video: media3 ExoPlayer over `Media3JavascriptBridge`. No IMA, DAI or other ad SDK in the Java code (no `com.google.ads.interactivemedia`). Native libs are only Sentry.
- Manifest: `LEANBACK_LAUNCHER`, `android.software.leanback` required. Launcher name "MediasetInfinity". The Amazon permission from 2.15.1 is gone.
- The WebView loads `https://static1.mediasetplay.mediaset.it/esp/app/ctv-lng/androidtv/index.html` (web app `2.4.12-PROD`, `TENANT: "esp"`, `PROPERTY: "MITELE"`). The web bundle is shared with Italy (`ita`) and Joyn (Germany); the tenant and remote config pick the behaviour.

**Spain remote config** (`static3.mediasetplay.mediaset.it/config/1_852575063955_web_ebd582910068c30a56e266.json`, `rtiLabPlayerKit`), compared with Italy's:

| Key | Spain | Italy |
|---|---|---|
| `googleIMA.enabled` / `serverUrl` | true / `pubads.g.doubleclick.net/gampad/ads` | same |
| `googleIMA.springServeBaseUrl` | `tv.springserve.com/tcir/47181` | (n/a) |
| `freewheel.serverUrl` | `7cf6f.v.fwmrm.net` | same |
| `googleTagless.serverUrl` (pause ad) | `pubads.g.doubleclick.net/gampad/adx` | same |
| `googleIMA.daiEnabled` | **true** (network 20370287687) | false |
| `disableOpenAppAdv` (launch ad) | **false** (iu `/20370287687/ctvmitele/vid-pub/portada`) | true |
| `disableAdWelcomeAdv` | true | false |
| `dynamicAdvActive` | true (`api-test.cloud.mediaset.net/personalisation/v3/advslots`) | false |
| `JoynAds.enabled` | absent | absent |

The IMA script loads from Mediaset's own host (`APP_IMA_SDK_URL` = `static3.mediasetplay.mediaset.it/ima/v3/ima3.js`), so it isn't affected by blocking Google hosts.

**Why the Italian seam carries over.** Every ad decision host Spain uses (`fwmrm.net`, `doubleclick.net`, `springserve.com`, plus `2mdn.net` creatives) is already in `MediasetAdBlocker`. The launch ad's IMA `AD_ERROR` handler calls `abort()`, which calls the splash callback with "no ad", so a blocked call continues into the app. DAI: the web app only reads a `dai` field from Mediaset's playback check; there is no DAI SDK in the bundles, and the stream is fetched by the native player, outside the WebView. So blocking can't break DAI live channels, and it can't remove their stitched ads either.

**Patch.** `mediasetspain/ads/SkipAdsPatch.kt` hooks the shell's `shouldInterceptRequest` and calls the shared `MediasetAdBlocker` (logcat tag `MediasetAds`, `blocked ad call: <host><path>`). Drift check: `OK` on 8.1.19.

**Open leads.** Launch ad (Spain-only path) and `dynamicAdvActive` advslots were never field-tested in Italy. If an ad still shows, the AdGuard / logcat host list will say which call slipped through.

## 8.1.20 (Fire TV build)

Pulled by the reporter from his Fire TV (2026-12-16): a single APK, versionCode 26072015, flavor `firetvEspProd`, with the Amazon `COMRADE_CAPABILITIES` permission and the `com.amazon.webview` library. It loads `.../esp/app/ctv-lng/firetv/index.html`: the same web app version (2.4.12) and the same Spain remote config as the Android TV path. So Google Play and the Amazon Appstore ship different flavors under one package, and the patched 8.1.19 (Android TV) build won't install over the store 8.1.20 on a Fire TV.

**Second WebViewClient.** `BaseActivity$startWebViewFlow$1` is a one-time local-storage migration client: it serves a blank page for the old local origin, dumps the old localStorage in `onPageFinished`, and then `BaseActivity` installs `getClient()` again and loads the web app. `onCreate` also installs `getClient$1`. So `getClient$1` is the client the web app runs under. The fingerprint now also requires `shouldOverrideUrlLoading`, which only `getClient$1` overrides. Drift check `OK` on both 8.1.19 and 8.1.20.

## Field results (8.1.19, v1.69.1)

Xiaomi TV Box, 2026-12-16 (#390): no ads on demand. A pre-roll before live **Telecinco** when not signed in, and before Telecinco and **Cuatro** when signed in. Other channels had none, and after a reboot none at all.

What was checked about the live pre-roll:
- Content IMA ads come from `getImaData().adTagUrl` (`mds-bd-ctv-player` chunk), built from the blocked `pubads` / SpringServe hosts.
- The Joyn ads SDK (`ads-sdk-bundled-ott` chunk, `*.abs-prd.s.joyn.de`) only runs when the remote config has `JoynAds.enabled`. Spain's config has no Joyn block, and the player logs "JOYN_ADS disabled ... content without ads" otherwise.
- The native side has no IMA, and media3's `HlsInterstitialsAdsLoader` is bundled but unused by the app. The bridge just plays the URL it is given.
- `googleIMA.daiEnabled` is true for Spain, and Telecinco and Cuatro are the main channels. A pre-roll stitched into their DAI streams on the server would pass the blocker untouched. This is the leading explanation, not yet confirmed: the next step is a `MediasetAds` logcat while opening Telecinco live (a blocked ad call followed by an ad means a stitched ad).

## 2.15.1 (dropped)

> 2.15.1 no longer starts: it stays on the old blue Mitele loading screen (#390). Its patch
> (four native hooks, below) was removed in favour of the 8.1.19 one. Kept as research.


Issue [#390](https://github.com/ajstrick81/morphe-androidtv-patches/issues/390), 2026-12-13. Static analysis only: the app streams only in Spain and wasn't installed on a device.

## Build

| Source | Version (code) | minSdk / target | Splits |
|---|---|---|---|
| APKPure `.xapk` | 2.15.1 (597) | 22 / 34 | base, `config.armeabi_v7a`, `config.xhdpi`, languages |

The manifest has a `LEANBACK_LAUNCHER` activity, `android.software.leanback` and the Amazon `COMRADE_CAPABILITIES` permission, so the same build serves Google TV and Fire TV. Play listing last updated 2026-07-16. The launcher name is "MiTele".

## Architecture

- Despite the package name (Accedo XDK is normally a JS framework), this is a **native leanback app**, not a WebView shell. Only `assets/webview/web_sdk.html` exists, for a consent/ads SDK helper.
- App code: `es.mediaset.apptv` (UI), `es.mediaset.data` / `es.mediaset.domain`. Mostly unobfuscated.
- Player: Mediaset's SDK `com.mediaset.player_sdk_android` (`VideoPlayerSdk`, `BasePlayerFragment`, `PlayerVodFragment`, `PlayerLiveFragment`, `PlayerOfflineFragment`) on ExoPlayer 2. The app drives it through `es.mediaset.apptv.handlers.player.PlayerHandler` (which implements the SDK listener, including `getAdTag`).
- Ad module: `com.mediaset.videoads` (`VideoAdsComponent` for the launch IMA ad, `TVAdPauseView`, `AdInContentView`, `AdProviderImpl.getAdDisplayUrl`).
- Also present: Google IMA, Google Mobile Ads, Permutive, Adobe, Conviva, NPAW, comScore, GfK, Didomi, Gigya.

## Ad flow

- **Pre-roll / mid-roll (VOD and live).** `preparePlayback(adTag, showPrerolls)` stores both and binds the player service. `onPlayerServiceBound`:
  - `showPrerolls` true and `adTag` non-null → `adsRequest(adTag)` → `AdsLoader.requestAds` (the only call in the app).
  - `showPrerolls` true and `adTag` null → does nothing (would stall).
  - `showPrerolls` false → `hideAdPlayer()`, `setGfk(null)`, then a coroutine waits 2 s and calls `onPlayerDidSetup()` (content starts). Trailers call `onPlayerDidSetup()` directly.
  - VOD passes `showPrerolls = (arg1 && !arg3)` from `onVideoDelivered`; live passes its first argument from `onPlaybackAllowedByOffersAndParentalControl`.
  - Mid-rolls: `onPlayerAdBreakReady` sets `isMidrollReady`, `onPlayerAdsCompleted` → `playMidroll()` → `getAdsManager().start()`. No request, no AdsManager, no mid-rolls.
- **Live DAI.** `PlayerLiveFragment.playDaiContent` / `playDaiContentList` when `isDai`. Server-stitched; not touched.
- **Launch ad.** `SplashActivity.goToNextActivity` and `CMPCustomActivity.goToAdActivity` always open `AdActivity`. Its view model loads an ad tag; the observer calls `initAds(tag)` → `VideoAdsComponent.adsRequest`. `onAdsCompleted`, `onAdsError` and a back key press all call `goToMainActivity()` (→ `ScreenHostActivity`, forwarding data, action and `force_autoplay_on_fire_tv`).
- **Pause ad.** `PlayerActivity` calls `TVAdPauseView.showAdOnPause(AdDataResponse)` when the in-content view isn't showing and the user isn't Plus.
- **In-content banner.** `PlayerActivity.showAdInContent` → `AdInContentView.showAdInContent(AdDataResponse)`.

## What the patch does

`showPrerolls` is forced false (adTag kept, to avoid the null-tag stall); `initAds` calls `goToMainActivity()` and returns; the pause and banner views return before showing. Each hook logs under the `MediasetSpainAds` tag.

## Open leads

- **Live DAI.** Check what `isDai` keys off, and whether a non-DAI live URL exists for those channels (it may be the broadcast feed with its own breaks).
- **Ad image requests.** The pause/banner hooks skip display only. `AdProviderImpl.getAdDisplayUrl` (a suspend function) is where the request is made, if removing the request itself is worth it.
- **`PlayerViewModel.isPlus()`** gates the pause ad. Don't force it: it is the subscription flag and would go beyond ad removal.
