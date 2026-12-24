package ajstrick81.morphe.patches.ziggo.privacy

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * Hook 1. The `horizon_analytics` Flutter channel, which drives Conviva.
 * 5.31.15512: `Ll8/a;->onMethodCall`. Unique: only this handler knows both method
 * names. Content-safe: every call except `getConvivaVersion` already replies "".
 */
internal object ConvivaChannelFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("getConvivaVersion", "startSession", "trackPlaybackEvent"),
)

/**
 * Hook 2. Handler behind `configureWithAppId`, the only place the Adobe SDK gets
 * its app ID. 5.31.15512: `Ld9/d;->invoke`. Unique: the event name appears once in
 * the DEX. Content-safe: it already returns null when no app ID is passed.
 */
internal object AdobeConfigureFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    strings = listOf("config.appId", "Configure with App ID"),
)

/** `FirebaseCrashlytics.setCrashlyticsCollectionEnabled(Boolean)`, renamed by R8. */
internal fun Instruction.isBooleanSetterCall(): Boolean {
    if (opcode != Opcode.INVOKE_VIRTUAL) return false
    val reference = (this as? ReferenceInstruction)?.reference as? MethodReference ?: return false
    return reference.returnType == "V" &&
        reference.parameterTypes.map { it.toString() } == listOf("Ljava/lang/Boolean;")
}

/**
 * Hook 3. The Crashlytics plugin's on/off call from Dart. 5.31.15512: `LX9/c;->run`.
 * The reply string also appears in a sibling that only reads the state, so the
 * matcher requires the setter call as well.
 */
internal object CrashlyticsToggleFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("isCrashlyticsCollectionEnabled"),
    custom = { method, _ ->
        method.implementation?.instructions?.any { it.isBooleanSetterCall() } == true
    },
)
