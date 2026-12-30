package ajstrick81.morphe.patches.channel4.ads

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Channel 4 Android TV (com.channel4.ondemand) — ad seam.
//
// Recon of 1.0.3: the APK is a thin shell (Google's "PSB wrapper", package
// external.androidtv.psbwrapper) around a WebView. It loads Channel 4's remote web app
// (google.bsd.client.streaming.channel4.com/webapp/), which also plays the video
// (Shaka Player + Widevine inside the WebView). There is no ad SDK in the APK.
//
// The web app picks on-demand ads itself. Before a programme starts it makes ONE
// FreeWheel ad request and reads pre-rolls, mid-rolls and pause ads from the answer:
//   1. through Channel 4's own ad proxy (host comes from the playback API), and
//   2. if the proxy fails, directly from FreeWheel (*.fwmrm.net).
// So blocking only one of the two leaves the other working. An answer with no ad slots is
// normal to the app: it goes straight to the programme.
//
// Live channels are a different path (stream-stitched, Yospace when enabled) and are
// not touched.
// ─────────────────────────────────────────────────────────────────────────────

// Hook 1: the class of the shell's WebViewClient (PSBWrapperWebViewClient on 1.0.3).
//
// The app's client does NOT override shouldInterceptRequest, so there is no method to
// hook. This fingerprint only finds the class (through its onPageStarted override) and
// the patch adds the override to it. It is the only WebViewClient subclass in the APK,
// so the superclass is enough to pin it without relying on the class name.
object WebViewClientFingerprint : Fingerprint(
    name = "onPageStarted",
    returnType = "V",
    parameters = listOf(
        "Landroid/webkit/WebView;",
        "Ljava/lang/String;",
        "Landroid/graphics/Bitmap;",
    ),
    custom = { _, classDef ->
        classDef.superclass == "Landroid/webkit/WebViewClient;"
    },
)
