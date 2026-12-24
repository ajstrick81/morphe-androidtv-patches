package ajstrick81.morphe.patches.ziggo.ads

import ajstrick81.morphe.patches.shared.arch.requirePresentNativeAbis
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.ResourcePatchContext

// ─────────────────────────────────────────────────────────────────────────────
// Ziggo GO TV is a Flutter app: the ad logic is Dart compiled ahead of time into
// lib/<abi>/libapp.so, not DEX. Unlike Netflix's downloaded JavaScript, that code
// is fixed inside the APK, so a one-instruction edit at patch time is enough. No
// Frida gadget, no memory scan, and nothing to re-apply at runtime.
//
// Both edits do the same thing: inside an async "should this ad show?" function,
// branch to the instruction where that function already returns `false`. The app
// then takes its own no-ad path.
//
// Why not blank the JSON config keys instead: both checks default to TRUE when
// their config value is missing, so removing the key would turn the ads on.
//
// Located by shape, never by address. `??` masks everything that moves between
// builds (call targets, object-pool offsets, class ids, dispatch offsets). Each
// signature must match exactly once, and the edit site and its target must hold
// the expected instructions, or the patch stops without writing anything.
// ─────────────────────────────────────────────────────────────────────────────

private const val MAIN_LIB = "libapp.so"

/**
 * @param signature instruction words as hex bytes, `??` = any byte.
 * @param editAt byte offset of the instruction to replace, from the signature start.
 * @param falseAt byte offset of the function's own "return false" instruction.
 */
internal data class NativeEdit(
    val abi: String,
    val signature: String,
    val editAt: Int,
    val original: String,
    val replacement: String,
    val falseAt: Int,
    val falseInsn: String,
)

/**
 * "Show a pause ad?" (reads `staticAdBreakOnPause`, then the `dpg_v2` route).
 * 5.31.15512: arm64 0x167bdc0, v7a 0x17b2914. The function can answer "yes" by two
 * routes, so the branch sits right after the async setup and skips both.
 */
internal val PAUSE_AD_EDITS = listOf(
    NativeEdit(
        abi = "arm64-v8a",
        signature = """
            a3 03 5f f8 64 b0 40 b8 84 80 1c 8b a4 03 1e f8
            85 f0 5f f8 a5 7c 4c d3 a5 83 1e f8 ?? ?? ?? ??
            e1 00 00 54 80 f0 47 b8 00 80 1c 8b ?? ?? ?? ??
            1f 00 10 6b 00 11 00 54 06 00 00 14 80 b0 45 b8
            00 80 1c 8b ?? ?? ?? ?? 1f 00 10 6b 80 10 00 54
            01 70 46 b8 21 80 1c 8b 3f 00 16 6b 61 00 00 54
            e0 03 16 aa 0d 00 00 14 20 b0 41 b8 00 80 1c 8b
            01 f0 5f f8 21 7c 4c d3 f0 03 00 aa e0 03 01 aa
            e1 03 10 aa ?? ?? ?? ?? ?? ?? ?? ?? ?? ?? ?? ??
            be 7a 7e f8 c0 03 3f d6 1f 00 16 6b 61 00 00 54
            c3 82 00 91 02 00 00 14 e3 03 00 aa a0 83 5e f8
        """,
        editAt = 0,
        original = "a3 03 5f f8", // ldur x3, [x29, #-0x10]
        replacement = "91 00 00 14", // b +0x244 -> return false
        falseAt = 580,
        falseInsn = "c0 c2 00 91", // add x0, NULL, #0x30 (false)
    ),
    NativeEdit(
        abi = "armeabi-v7a",
        signature = """
            08 30 1b e5 07 40 93 e5 10 40 0b e5 01 60 14 e5
            56 66 f3 e7 0c 60 0b e5 ?? ?? ?? ?? 0c 00 56 e1
            04 00 00 1a 7b 00 94 e5 ?? ?? ?? ?? 0c 00 50 e1
            8e 00 00 0a 03 00 00 ea 57 00 94 e5 ?? ?? ?? ??
            0c 00 50 e1 8b 00 00 0a 38 80 9a e5 63 10 90 e5
            08 00 51 e1 02 00 00 1a 08 30 a0 e1 38 00 9a e5
            0b 00 00 ea 17 00 91 e5 01 10 10 e5 51 16 f3 e7
            00 c0 a0 e1 01 00 a0 e1 0c 10 a0 e1 ?? ?? ?? ??
            ?? ?? ?? ?? 00 e1 87 e0 ?? ?? ?? ?? 3e ff 2f e1
            38 30 9a e5 03 00 50 e1 01 00 00 1a 3c 40 9a e5
            00 00 00 ea 00 40 a0 e1 0c 00 1b e5
        """,
        editAt = 0,
        original = "08 30 1b e5", // ldr r3, [fp, #-8]
        replacement = "98 00 00 ea", // b +0x268 -> return false
        falseAt = 616,
        falseInsn = "40 00 9a e5", // ldr r0, [THR, #0x40] (false)
    ),
)

/**
 * "Play an ad when fast-forwarding in replay?" 5.31.15512: arm64 0x16285e0, v7a
 * 0x175e9f0. A sibling function with the same tail reads a different config field;
 * the signature starts early enough to include the field read that tells them apart.
 */
internal val FAST_FORWARD_AD_EDITS = listOf(
    NativeEdit(
        abi = "arm64-v8a",
        signature = """
            22 70 46 b8 42 80 1c 8b 5f 00 16 6b 61 00 00 54
            e1 03 16 aa 0a 00 00 14 41 70 40 b8 21 80 1c 8b
            3f 00 16 6b 61 00 00 54 e1 03 16 aa 04 00 00 14
            22 70 40 b8 42 80 1c 8b e1 03 02 aa 3f 00 16 6b
            61 00 00 54 c2 82 00 91 02 00 00 14 e2 03 01 aa
            e1 03 00 aa a2 03 1e f8 ?? ?? ?? ?? e1 03 00 aa
            a1 83 1d f8 ?? ?? ?? ?? e1 03 00 aa a0 03 5e f8
            00 01 20 37 d0 82 00 91 3f 00 10 6b a1 00 00 54
            a1 03 5f f8 a2 83 5e f8 ?? ?? ?? ?? 02 00 00 14
            c0 c2 00 91
        """,
        editAt = 112,
        original = "00 01 20 37", // tbnz w0, #4, +0x20 (only when the flag is false)
        replacement = "08 00 00 14", // b +0x20 -> return false
        falseAt = 144,
        falseInsn = "c0 c2 00 91",
    ),
    NativeEdit(
        abi = "armeabi-v7a",
        signature = """
            38 10 9a e5 63 30 92 e5 01 00 53 e1 01 00 00 1a
            38 20 9a e5 06 00 00 ea 03 20 93 e5 01 00 52 e1
            01 00 00 1a 38 20 9a e5 01 00 00 ea 03 30 92 e5
            03 20 a0 e1 01 00 52 e1 00 00 00 1a 3c 20 9a e5
            00 10 a0 e1 10 20 0b e5 ?? ?? ?? ?? 00 10 a0 e1
            14 10 0b e5 ?? ?? ?? ?? 00 20 a0 e1 10 10 1b e5
            3c 00 9a e5 00 00 51 e1 05 00 00 1a 00 00 52 e1
            03 00 00 1a 08 10 1b e5 0c 20 1b e5 ?? ?? ?? ??
            00 00 00 ea 40 00 9a e5
        """,
        editAt = 104,
        original = "05 00 00 1a", // bne +0x1c (only when the flag is false)
        replacement = "05 00 00 ea", // b +0x1c -> return false
        falseAt = 132,
        falseInsn = "40 00 9a e5",
    ),
)

private const val ANY = -1

private fun String.toByteSpec(): IntArray =
    trim().split(Regex("\\s+")).map { if (it == "??") ANY else it.toInt(16) }.toIntArray()

private fun ByteArray.matchesAt(offset: Int, spec: IntArray): Boolean {
    if (offset < 0 || offset + spec.size > size) return false
    for (i in spec.indices) {
        if (spec[i] != ANY && (this[offset + i].toInt() and 0xFF) != spec[i]) return false
    }
    return true
}

/** Instructions are 4-byte aligned on both ABIs, so stepping by 4 is exact. */
private fun ByteArray.findAll(spec: IntArray): List<Int> =
    (0..size - spec.size step 4).filter { matchesAt(it, spec) }

/**
 * Applies [edits] to every ABI present in the APK. Everything is checked first and
 * written last, so a miss on one ABI never leaves the other one half-patched.
 */
internal fun ResourcePatchContext.applyNativeEdits(what: String, edits: List<NativeEdit>) {
    val pending = requirePresentNativeAbis(appName = "Ziggo GO TV", mainLib = MAIN_LIB).map { abi ->
        val edit = edits.singleOrNull { it.abi == abi }
            ?: throw PatchException("Ziggo GO TV: no $what edit for $abi")
        val file = get("lib/$abi/$MAIN_LIB")
        val bytes = file.readBytes()

        val hits = bytes.findAll(edit.signature.toByteSpec())
        val start = hits.singleOrNull() ?: throw PatchException(
            "Ziggo GO TV: the $what check matched ${hits.size} times in $abi/$MAIN_LIB " +
                "(expected 1). This app version needs a new signature.",
        )
        if (!bytes.matchesAt(start + edit.editAt, edit.original.toByteSpec()) ||
            !bytes.matchesAt(start + edit.falseAt, edit.falseInsn.toByteSpec())
        ) {
            throw PatchException("Ziggo GO TV: unexpected code around the $what check in $abi/$MAIN_LIB")
        }

        edit.replacement.toByteSpec().forEachIndexed { i, value ->
            bytes[start + edit.editAt + i] = value.toByte()
        }
        file to bytes
    }
    pending.forEach { (file, bytes) -> file.writeBytes(bytes) }
}
