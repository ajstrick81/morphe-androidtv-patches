# Mediaset Infinity España TV (`tv.accedo.mitele_xdk`): recon notes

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
