# Mediaset Infinity España (`com.mitelelite`): recon notes

> **Status (2026-12-13): the `com.mitelelite` patch was removed.** It targeted the wrong app.
> `com.mitelelite` is the phone/tablet app; on TVs Mediaset España ships a separate app,
> **Mediaset Infinity España TV** (`tv.accedo.mitele_xdk`, built on Accedo's XDK). The
> reporter in [#390](https://github.com/ajstrick81/morphe-androidtv-patches/issues/390#issuecomment-7670104976)
> confirmed it: the phone patch ran on a Fire TV but showed the phone UI and then a black
> screen. The notes below are kept as research for anyone who revisits the phone app.
>
> **Field results on 7.0.21 (Poco X7 Pro phone, #390):** no app-open ad, no ads on two VOD
> shows, but **live channels looped forever** (with Google and e-mail accounts); pressing
> *Restart* played the channel. Likely cause, not yet confirmed in code: live channels use
> IMA DAI, and `enabled()` returning false also switches off the IMA controller (`player.kit.x`)
> that the DAI stream setup goes through, so a live stream URL is never produced. Restart
> takes the non-DAI path, which is why it worked.
>
> **Next step: the TV app.** `tv.accedo.mitele_xdk` (Play listing updated 2026-07-16) needs its
> own recon. Accedo XDK apps are usually a thin Android shell around a hosted JS/HTML app,
> which would make the Italian Mediaset patch (`patches/.../mediaset/`, WebView
> `shouldInterceptRequest` ad-host blocking) the closest sibling. Not verified: the APK
> hasn't been pulled yet.

Issue [#390](https://github.com/ajstrick81/morphe-androidtv-patches/issues/390), 2026-12-12. Static analysis only. The app streams only in Spain and wasn't installed on a device.

## Which build is the TV build

APKMirror lists two variants per release under the same package:

| Variant | Version (code) | minSdk | leanback | Notes |
|---|---|---|---|---|
| (universal) (120-640dpi) (Android 7.0+) | 7.0.21 (700021006) | 24 | yes (`android.software.leanback`, `required=false`) | The build TVs get. Targeted. |
| (universal) (120-480dpi) (Android 12L+) | 7.2.19 (702019001) | 32 | no | Phone/tablet build (`core_phoneRelease` symbols, no leanback feature). Not targeted. |

APKMirror file names can lie: the 7.2.19 bundle was downloaded with a `7.0.21` file name. Check `info.json` or `apktool.yml`, not the file name. Neither build has a `LEANBACK_LAUNCHER` activity. 7.0.21 is installable on TVs because of the leanback/touchscreen `uses-feature required=false` pair. The Play listing (seen from the US) shows only Phone, Desktop and Tablet.

## Architecture (7.0.21)

- Native Kotlin app, heavily R8-renamed (64% short class names). It is **not** related to the Italian Mediaset Infinity TV app (a WebView shell, see `patches/.../mediaset/`), even though the two share the RTI Lab player kit name space.
- Player: Mediaset's RTI Lab player kit (`it.mediaset.lab.player.kit`) on media3. Its config classes (`config/AdConfig`, `AdProviderConfig`, `GoogleIMA`, `GoogleTagless`) keep their real names.
- Ads: Google IMA SDK. The kit asks `l4.c(type)` for a `GoogleIMA` config per content type. `PlayerView.a(PlayerView, internal.d)` starts the ad flow only when mode is `"standard"`, the config exists, `enabled()` is true and `PlayerView.J()` is false. `J()` returns true when `skipAdsVod` / `skipAdsRestart` / `skipAdsLive` is set for the content type (VOD `b7`, restart `i6`, live `g3`), or when there is no config.
- Live DAI: `j5.apply` builds a DAI stream when `daiEnabled()` is true, the item is live and `RTILabPlaybackInfo.dai()` has an asset key and format. Otherwise it calls the same `PlayerView.t(w0, null)` with no DAI info.
- App-open ad: `ui/openapp/OpenAppAdCallHelper.showOpenAppAdCallFragment` (suspend). If the open-app status flag is false it unlocks its mutex and returns `Unit`.
- Interstitials: `cv/h.showInterstitialAd(IPage)` posts an `mu/b(AdvContext)` event to the event manager.
- Also present: Google Mobile Ads, Nielsen, comScore, Contentsquare, Airship, Didomi, Adobe, NPAW (`lma.npaw.com`), Permutive/AppNexus.

## What the patch does

See `patches/src/main/kotlin/ajstrick81/morphe/patches/mediasetspain/`. `enabled()` returns false, the open-app ad returns `Unit` and `showInterstitialAd` returns early. All three were confirmed in the patched APK's smali.

## Open leads

- **Live DAI.** Setting `daiEnabled()` to false would send DAI channels through the kit's non-DAI path. That feed is most likely the broadcast stream with the channel's own ad breaks, so it would trade targeted ads for broadcast ads. It has not been tried.
- **Remote config.** The `skipAds*` flags come from the remote player config (`PlayerKitConfig.kitConfig()`). Forcing them would be an alternative to `enabled()`.
- **7.2.x.** If a tester shows 7.2.x running on a TV, check that the same config class names survived (they did in the 7.2.19 phone build scanned here).

SeamHunter scans: `E:\Morphe\seamhunter-testbed\com.mitelelite\7.0.21-tv.autopsy` (TV) and `7.2.19.autopsy` (phone).
