package ajstrick81.morphe.patches.xbox.ads

import ajstrick81.morphe.patches.xbox.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private const val HELPER = "Lajstrick81/morphe/extension/xbox/ads/XboxAdSlateHelper;"

@Suppress("unused")
val adSlatePatch = bytecodePatch(
    name = "Xbox pre-game ad slate",
    description = "Covers and mutes the video ads that play before a free Xbox cloud gaming " +
        "session. The ads still run underneath for their full length, because watching them " +
        "is what unlocks the session: this does not skip them or shorten the wait. " +
        "Game Pass and Cloud Playtime sessions have no ads and are not changed.",
) {
    compatibleWith(Constants.COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        // The eager .method is deliberate: this is the patch's only hook, so a miss must
        // fail loudly instead of producing an APK that silently does nothing.
        CordovaPageFinishedFingerprint.method.addInstructions(
            0,
            "invoke-static { p1 }, $HELPER->attach(Landroid/webkit/WebView;)V",
        )
    }
}
