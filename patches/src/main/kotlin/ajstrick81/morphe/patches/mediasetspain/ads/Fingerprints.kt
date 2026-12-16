package ajstrick81.morphe.patches.mediasetspain.ads

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Mediaset Infinity España TV (tv.accedo.mitele_xdk) — ad seam.
//
// Recon of 8.1.19 (versionCode 26071618, #390), pulled from a reporter's Xiaomi TV
// Box. From 8.x the app is no longer the old native "MiTele" app (2.15.1, which
// no longer starts). It is now the SAME shell as the Italian Mediaset Infinity
// Android TV app, built as the `androidtvEspProd` flavor: MainActivity is
// it.mediaset.mediasetplay.ctv.MainActivity, BaseActivity hosts a WebView, and video
// plays in a native media3 ExoPlayer driven over Media3JavascriptBridge. There is no
// ad SDK in the Java code.
//
// The WebView loads Mediaset's remote web app for the Spain tenant
// (static1.mediasetplay.mediaset.it/esp/app/ctv-lng/androidtv/index.html, web app
// 2.4.12, TENANT "esp"). Its remote config
// (static3.mediasetplay.mediaset.it/config/1_852575063955_web_ebd582910068c30a56e266.json)
// sets the ad calls:
//   • VOD/live video ads: Google IMA VMAP from pubads.g.doubleclick.net/gampad/ads,
//     optionally wrapped by SpringServe (tv.springserve.com); FreeWheel
//     (7cf6f.v.fwmrm.net) is also configured.
//   • Launch ("open app") ad: IMA, iu /20370287687/ctvmitele/vid-pub/portada. On an
//     ad error the splash code calls abort(), which carries on into the app.
//   • Pause ad: Google tagless display from pubads.g.doubleclick.net/gampad/adx.
//   • googleIMA.daiEnabled = true (Italy: false). DAI streams come back from
//     Mediaset's own playback check and the native player fetches them, so they
//     never pass through the WebView and are not touched.
//
// Every request the web app makes goes through the shell's own
// WebViewClient.shouldInterceptRequest (BaseActivity$getClient$1), the same seam as
// the Italian patch. Answering the ad hosts there with an empty response stops the
// ad decision itself (see MediasetAdBlocker).
// ─────────────────────────────────────────────────────────────────────────────

// Hook 1: BaseActivity$getClient$1.shouldInterceptRequest(WebView, WebResourceRequest)
// on 8.1.19 (.locals 5, so v0 is free at index 0).
//
// Structurally identical to the Italian fingerprint (mediaset/ads/Fingerprints.kt):
// it is the only WebViewClient subclass under the ctv package, and the shell's own
// classes are not obfuscated. Pinned to that package so it can't match a WebViewClient
// from a library (androidx.webkit, Sentry, ...). Content-safe: non-ad requests fall
// through to the original method unchanged.
object ShouldInterceptRequestFingerprint : Fingerprint(
    name = "shouldInterceptRequest",
    returnType = "Landroid/webkit/WebResourceResponse;",
    parameters = listOf("Landroid/webkit/WebView;", "Landroid/webkit/WebResourceRequest;"),
    custom = { _, classDef ->
        classDef.type.startsWith("Lit/mediaset/mediasetplay/ctv/") &&
            classDef.superclass == "Landroid/webkit/WebViewClient;"
    },
)
