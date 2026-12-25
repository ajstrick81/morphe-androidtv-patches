package ajstrick81.morphe.patches.xbox.debug

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Hook 2: SystemWebViewClient.shouldInterceptRequest(WebView, WebResourceRequest)
//   3.3.1: .registers 3, so p2 = v2 (the request), valid at index 0.
//   Unique: the class has a second overload taking (WebView, String); the parameter
//   list tells them apart. MainActivity$1, the installed client, overrides neither.
//   Content-safe: the hook only reads the request. The original body still decides the
//   response, so nothing is blocked or changed.
// ─────────────────────────────────────────────────────────────────────────────
internal object CordovaInterceptRequestFingerprint : Fingerprint(
    definingClass = "Lorg/apache/cordova/engine/SystemWebViewClient;",
    name = "shouldInterceptRequest",
    returnType = "Landroid/webkit/WebResourceResponse;",
    parameters = listOf("Landroid/webkit/WebView;", "Landroid/webkit/WebResourceRequest;"),
)
