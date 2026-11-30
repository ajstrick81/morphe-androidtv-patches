package ajstrick81.morphe.patches.bbciplayer.compatibility

import ajstrick81.morphe.patches.bbciplayer.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.stringOption
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

// Default model code: X3 (Google TV Streamer) was confirmed on a Thomson Streaming Box Plus 270.
// The codes come from the app's own table, and BBC decides support from the code alone.
// If BBC stops accepting X3, try P1 or X2 first.
@Suppress("unused")
val bbcIPlayerStreamerCompatibilityPatch = bytecodePatch(
    name = "Make iPlayer work on more TVs",
    description = "Lets iPlayer start on Android TVs without the BBC TV feature and reports a Google TV " +
        "model in its web player's user agent, so iPlayer stops saying the TV is unsupported. " +
        "For use in the UK. BBC sign-in, geographic checks and DRM still apply.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)

    val modelCode by stringOption(
        key = "modelCode",
        default = "X3",
        values = mapOf(
            "Chromecast with Google TV 4K (P1)" to "P1",
            "Chromecast with Google TV HD (X2)" to "X2",
            "Google TV Streamer (X3)" to "X3",
        ),
        title = "TV model code",
        description = "Model code iPlayer puts in its user agent. Change it if BBC stops accepting the default.",
        required = true,
        validator = { value -> value != null && Regex("^[A-Za-z0-9]{1,8}$").matches(value) },
    )

    execute {
        // Report the BBC TV feature as present.
        BbcFeatureCheckFingerprint.instructionMatches.last().let { match ->
            val register = match.getInstruction<OneRegisterInstruction>().registerA
            BbcFeatureCheckFingerprint.method.replaceInstruction(match.index, "const/16 v$register, 0x1")
        }

        // Treat the TV as a Google TV board, not a certified model, so the app builds its own
        // Google TV user agent. Only the model code in that user agent changes.
        val matches = WebViewUserAgentFingerprint.instructionMatches
        val method = WebViewUserAgentFingerprint.method
        fun register(i: Int) = matches[i].getInstruction<OneRegisterInstruction>().registerA

        method.replaceInstruction(matches[1].index, "const/16 v${register(1)}, 0x0")
        method.replaceInstruction(matches[4].index, "const/16 v${register(4)}, 0x1")
        for (i in 6..8) {
            method.replaceInstruction(matches[i].index, "const-string v${register(i)}, \"$modelCode\"")
        }
    }
}
