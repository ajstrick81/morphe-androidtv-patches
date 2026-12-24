package ajstrick81.morphe.patches.netflix.misc.clone

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger

// ─────────────────────────────────────────────────────────────────────────────
// Keep package-name-derived string keys at their stock value (13.2.3+).
//
// From 13.2.3 build 27285, DexGuard's encrypted strings take part of their key
// from the running app's package name:
//
//     ctx.getApplicationContext().getPackageName().length() + 0x0c18561a
//     ctx.getApplicationContext().getPackageName().codePointAt(7) + 0xefb1
//
// com.netflix.ninja.clone keeps the first 17 characters, so codePointAt() reads
// the same character. length() does not: 23 instead of 17. The string then
// decrypts to garbage, is used as a reflected method name, and the handler
// throws RuntimeException. One of the sites is in NetflixApplication.onCreate.
//
// Replace the length with the stock package's. Only this exact sequence is
// touched (50 sites in 13.2.3, none in 13.2.1), so ordinary getPackageName()
// callers still see the clone's real name:
//
//     invoke-virtual {..}, …;->getApplicationContext()Landroid/content/Context;
//     move-result-object ..
//     invoke-virtual {..}, …;->getPackageName()Ljava/lang/String;
//     move-result-object vN
//     invoke-virtual {vN}, Ljava/lang/String;->length()I
//     move-result vM          ->  const/16 vM, <stock length>
//
// Unnamed on purpose: PatchLoader skips patches without a name, so this only
// runs as a dependency of Clone Netflix.
// ─────────────────────────────────────────────────────────────────────────────

private fun Instruction.calls(name: String): Boolean {
    if (opcode != Opcode.INVOKE_VIRTUAL) return false
    val reference = (this as? ReferenceInstruction)?.reference as? MethodReference ?: return false
    return reference.name == name && reference.parameterTypes.isEmpty()
}

/** Indices of the `move-result` that receives a package-name length used as a key. */
private fun Method.packageLengthKeyIndices(): List<Int> {
    val code = implementation?.instructions?.toList() ?: return emptyList()
    return (0..code.size - 6).filter { i ->
        code[i].calls("getApplicationContext") &&
            code[i + 1].opcode == Opcode.MOVE_RESULT_OBJECT &&
            code[i + 2].calls("getPackageName") &&
            code[i + 3].opcode == Opcode.MOVE_RESULT_OBJECT &&
            code[i + 4].calls("length") &&
            (code[i + 4] as FiveRegisterInstruction).registerC ==
            (code[i + 3] as OneRegisterInstruction).registerA &&
            code[i + 5].opcode == Opcode.MOVE_RESULT
    }.map { it + 5 }
}

internal val stockPackageKeyPatch = bytecodePatch {
    execute {
        // Read before Clone Netflix renames the package in finalize {}.
        val stockLength = packageMetadata.packageName.length

        // Collect first: mutableClassDefBy swaps the class map entry, which must
        // not happen mid-iteration.
        val targets = mutableListOf<String>()
        classDefForEach { classDef ->
            if (classDef.methods.any { it.packageLengthKeyIndices().isNotEmpty() }) {
                targets += classDef.type
            }
        }

        var sites = 0
        targets.forEach { type ->
            mutableClassDefBy(type).methods.forEach { method ->
                val instructions = method.implementation?.instructions?.toList() ?: return@forEach
                method.packageLengthKeyIndices().forEach { index ->
                    val register = (instructions[index] as OneRegisterInstruction).registerA
                    method.replaceInstruction(index, "const/16 v$register, $stockLength")
                    sites++
                }
            }
        }

        if (sites > 0) {
            Logger.getLogger("Clone Netflix").info(
                "Pinned $sites package-name string keys to the stock length ($stockLength)",
            )
        }
    }
}
