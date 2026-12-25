package ajstrick81.morphe.patches.xbox.debug

import ajstrick81.morphe.patches.xbox.ads.CordovaPageFinishedFingerprint
import ajstrick81.morphe.patches.xbox.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private const val TRACE = "Lajstrick81/morphe/extension/xbox/debug/XboxAdTrace;"

@Suppress("unused")
val adDeliveryLoggerPatch = bytecodePatch(
    name = "Xbox ad delivery logger",
    description = "Debug only: records how the ads before a free Xbox cloud gaming session are " +
        "delivered (ad servers, video players, timing) to logcat and to a text file on the " +
        "device. Nothing is sent anywhere, and nothing is blocked or changed. IDs and query " +
        "values are removed, and Microsoft's own servers are logged by host name only.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        CordovaPageFinishedFingerprint.method.addInstructions(
            0,
            "invoke-static { p1 }, $TRACE->attach(Landroid/webkit/WebView;)V",
        )
        CordovaInterceptRequestFingerprint.method.addInstructions(
            0,
            "invoke-static { p2 }, $TRACE->onRequest(Landroid/webkit/WebResourceRequest;)V",
        )
    }
}
