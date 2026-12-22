package ajstrick81.morphe.patches.netflix.misc.firetv

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import ajstrick81.morphe.patches.netflix.shared.Constants
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

// ─────────────────────────────────────────────────────────────────────────────
// Tell Fire TV to launch the clone, not stock Netflix (#420, experimental).
//
// The clone answers Fire TV's capability request with stock's package, because
// the launch target is the literal "com.netflix.ninja" (see Fingerprints.kt).
// forumaster found (AFTKA, Fire OS 7.7.1.3) that Fire TV's capability records
// then point "Watch on Netflix" from Alexa and global search at stock Netflix.
// The clone itself already handles Fire TV's deep link: an
//   am start -n com.netflix.ninja.clone/com.netflix.ninja.MainActivity
//            --es amzn_deeplink_data http://www.netflix.com/watch/<id>
// opened the right title, warm and cold.
//
// This replaces that literal with context.getPackageName(), so the clone sends
// its own package (com.netflix.ninja.clone). The class name, extra name and
// partner ID stay as they are: MainActivity is still com.netflix.ninja.MainActivity
// in the clone (Clone Netflix pins every component to its real class). Without
// Clone Netflix, getPackageName() is com.netflix.ninja, so nothing changes.
//
// Not yet device-tested. Stock Netflix still answers the same request with its
// own package, and it isn't known whether Fire TV keeps one record per partner ID
// or which one it uses, so Fire TV may keep choosing stock. Opt-in, as a
// change beyond ad removal.
// ─────────────────────────────────────────────────────────────────────────────
@Suppress("unused")
val fireTvLaunchTargetPatch = bytecodePatch(
    name = "Fire TV: open search results in the clone",
    description = "Experimental, Fire TV only. Makes the clone tell Fire TV to launch the clone " +
        "instead of stock Netflix when you pick \"Watch on Netflix\" from Alexa or Fire TV search. " +
        "Not yet device-tested: Fire TV may still choose stock Netflix. Only the launch target " +
        "Netflix reports to the Fire TV launcher changes. Needs Clone Netflix. Opt-in.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)

    execute {
        val method = FireTvCapabilitiesFingerprint.method
        val hits = method.implementation!!.instructions.withIndex().filter { (_, insn) ->
            insn.opcode == Opcode.CONST_STRING &&
                ((insn as ReferenceInstruction).reference as StringReference).string == "com.netflix.ninja"
        }
        if (hits.size != 1) {
            throw PatchException("Expected one \"com.netflix.ninja\" in the Fire TV capability method, found ${hits.size}")
        }
        val (index, insn) = hits.single()
        val register = (insn as OneRegisterInstruction).registerA
        // p0 is the Context parameter of this static method; it is never reassigned (the
        // method still calls p0.sendBroadcast at the end).
        method.replaceInstruction(index, "invoke-virtual {p0}, Landroid/content/Context;->getPackageName()Ljava/lang/String;")
        method.addInstructions(index + 1, "move-result-object v$register")
    }
}
