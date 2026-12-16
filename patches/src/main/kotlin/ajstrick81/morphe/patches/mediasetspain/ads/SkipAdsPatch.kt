package ajstrick81.morphe.patches.mediasetspain.ads

import ajstrick81.morphe.patches.mediasetspain.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.smali.ExternalLabel

// Shared with the Italian patch: both apps are the same WebView shell and their web
// apps call the same ad hosts.
private const val AD_BLOCKER =
    "Lajstrick81/morphe/extension/mediaset/ads/MediasetAdBlocker;"

@Suppress("unused")
val mediasetSpainSkipAdsPatch = bytecodePatch(
    name = "Skip ads",
    description = "Blocks the Google IMA, Ad Manager, SpringServe and FreeWheel ad calls the " +
        "Mediaset Infinity España TV web app makes, so no pre-roll, mid-roll, launch or pause " +
        "ad is ever chosen. Live channels whose ads are stitched into the stream on the server " +
        "(Google DAI) and the channels' own broadcast ad breaks are not affected.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    extendWith("extensions/extension.mpe")

    execute {
        // Hook 1, at the top of the shell's shouldInterceptRequest: ask the extension
        // first. A non-null answer (an empty response for an ad host) is returned as-is;
        // null falls through to the app's original code via an external label bound to
        // the original first instruction. methodOrNull: a future miss skips the hook
        // instead of failing the whole patch.
        ShouldInterceptRequestFingerprint.methodOrNull?.apply {
            val original = getInstruction(0)
            addInstructionsWithLabels(
                0,
                """
                    invoke-static { p2 }, $AD_BLOCKER->intercept(Landroid/webkit/WebResourceRequest;)Landroid/webkit/WebResourceResponse;
                    move-result-object v0
                    if-eqz v0, :mediaset_spain_continue
                    return-object v0
                """,
                ExternalLabel("mediaset_spain_continue", original),
            )
        }
    }
}
