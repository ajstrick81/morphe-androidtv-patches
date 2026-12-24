package ajstrick81.morphe.patches.netflix.misc.clone

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.Method
import java.util.logging.Logger

// ─────────────────────────────────────────────────────────────────────────────
// Answer DexGuard's repackaging checks with a clean verdict (13.2.3+).
//
// Every protected component (NetflixApplication, MainActivity, the services,
// receivers and content providers) calls one of 42 public static wrappers by
// reflection. There are two kinds:
//
//     (Class,             int id, long flags, int seed) -> Object[4]   native checks
//     (Context, String[], int id, long flags, int seed) -> Object[4]   key attestation
//
// The second kind asks the Android keystore for an attestation certificate,
// which names the installed package and its signing key, so a renamed, re-signed
// clone should always fail it. On a failure the caller divides by zero, throws,
// or allocates a negative-size array on purpose.
//
// Result layout (each number is boxed in an int[1]):
//
//     native checks:    [0] id   [1] reasons   [2] state         [3] id ^ verdict
//     key attestation:  [0] id   [1] reasons   [2] id ^ verdict  [3] state
//
//     state = xorshift32(seed + K)          clean
//     state = xorshift32(seed + K + 0x10)   tampered
//
// Returning "id" twice is not enough. NetflixApplication.onCreate folds the
// state values into static fields that later components compare with constants,
// so the state must be exact as well. Both K values were read out of the app's
// own code and confirmed by running NetflixApplication.onCreate offline: it then
// stores the very constants the later checks expect. See
// docs/analysis/netflix/2026-12_13.2.3-bringup.md.
//
// Only the local verdict changes. Nothing is sent anywhere, and Widevine DRM and
// account checks are untouched.
//
// Unnamed on purpose: it only runs as a dependency, of both Clone Netflix and
// Disable Netflix CertCheck. Any re-signed build needs it, renamed or not.
// ─────────────────────────────────────────────────────────────────────────────

private enum class Check(val parameters: List<String>, val verdictSlot: Int, val stateSlot: Int) {
    NATIVE(listOf("Ljava/lang/Class;", "I", "J", "I"), verdictSlot = 3, stateSlot = 2),
    ATTESTATION(
        listOf("Landroid/content/Context;", "[Ljava/lang/String;", "I", "J", "I"),
        verdictSlot = 2,
        stateSlot = 3,
    ),
}

/** Per-version constants. [count] guards against a build that adds or drops wrappers. */
private class Expected(val stateKeys: Map<Check, Int>, val count: Map<Check, Int>)

private val EXPECTED = mapOf(
    "13.2.3 build 27285" to Expected(
        stateKeys = mapOf(Check.NATIVE to 0x7c674ef, Check.ATTESTATION to 0x5ff97751),
        count = mapOf(Check.NATIVE to 21, Check.ATTESTATION to 21),
    ),
)

private fun Method.tamperCheck(): Check? {
    if (returnType != "[Ljava/lang/Object;" || implementation == null) return null
    if (!AccessFlags.STATIC.isSet(accessFlags) || !AccessFlags.PUBLIC.isSet(accessFlags)) return null
    val types = parameterTypes.map { it.toString() }
    return Check.entries.firstOrNull { it.parameters == types }
}

/** Builds the clean result from the caller's own id and seed, then returns it. */
private fun cleanVerdict(check: Check, stateKey: Int): String {
    // The long takes two registers, so the seed sits three after the id.
    val id = check.parameters.indexOf("I")
    val seed = id + 3
    return """
        const/4 v0, 0x4
        new-array v0, v0, [Ljava/lang/Object;
        const/4 v1, 0x1
        const/4 v4, 0x0
        move/from16 v2, p$id
        new-array v3, v1, [I
        aput v2, v3, v4
        aput-object v3, v0, v4
        new-array v3, v1, [I
        aput v2, v3, v4
        const/4 v5, 0x${check.verdictSlot}
        aput-object v3, v0, v5
        move/from16 v2, p$seed
        const v5, $stateKey
        add-int/2addr v2, v5
        shl-int/lit8 v5, v2, 0xd
        xor-int/2addr v2, v5
        ushr-int/lit8 v5, v2, 0x11
        xor-int/2addr v2, v5
        shl-int/lit8 v5, v2, 0x5
        xor-int/2addr v2, v5
        new-array v3, v1, [I
        aput v2, v3, v4
        const/4 v5, 0x${check.stateSlot}
        aput-object v3, v0, v5
        return-object v0
    """
}

internal val cleanTamperVerdictPatch = bytecodePatch {
    execute {
        val expected = EXPECTED[packageMetadata.versionName] ?: return@execute

        // Collect first: mutableClassDefBy swaps the class map entry, which must
        // not happen mid-iteration.
        val targets = mutableListOf<String>()
        classDefForEach { classDef ->
            if (classDef.methods.any { it.tamperCheck() != null }) targets += classDef.type
        }

        val methods = targets.flatMap { type ->
            mutableClassDefBy(type).methods.mapNotNull { method -> method.tamperCheck()?.let { method to it } }
        }
        val found = methods.groupingBy { it.second }.eachCount()
        if (found != expected.count) {
            // A partial patch would only move the crash, so fail at patch time.
            throw PatchException("Expected tamper-check wrappers ${expected.count}, found $found")
        }

        methods.forEach { (method, check) ->
            method.addInstructions(0, cleanVerdict(check, expected.stateKeys.getValue(check)))
        }

        Logger.getLogger("Clean Tamper Verdict").info("Answered ${methods.size} tamper-check wrappers with a clean verdict")
    }
}
