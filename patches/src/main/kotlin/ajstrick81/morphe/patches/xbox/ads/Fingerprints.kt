package ajstrick81.morphe.patches.xbox.ads

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Xbox for Fire TV (gamepass.fire.tv): Apache Cordova shell around the remote web
// app at https://play.xbox.com/. There is no ad SDK in the dex. The ad pod and the
// check that unlocks a session both live in Microsoft's web app and servers.
//
// Hook 1: SystemWebViewClient.onPageFinished(WebView, String)
//   3.3.1: .registers 5, so p0..p2 = v2..v4, all valid at index 0.
//   Unique: one class, one method of that name; Cordova is not obfuscated here.
//   MainActivity$1 (the client the app actually installs) extends this class and
//   overrides only shouldOverrideUrlLoading, so every page load reaches this method.
//   Content-safe: the hook only hands the WebView to the slate helper. The original
//   body, including Cordova's own bridge injection, runs unchanged after it.
// ─────────────────────────────────────────────────────────────────────────────
internal object CordovaPageFinishedFingerprint : Fingerprint(
    definingClass = "Lorg/apache/cordova/engine/SystemWebViewClient;",
    name = "onPageFinished",
    returnType = "V",
    parameters = listOf("Landroid/webkit/WebView;", "Ljava/lang/String;"),
)
