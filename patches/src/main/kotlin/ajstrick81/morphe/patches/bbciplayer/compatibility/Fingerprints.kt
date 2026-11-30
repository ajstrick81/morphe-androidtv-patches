package ajstrick81.morphe.patches.bbciplayer.compatibility

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.StringComparisonType
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.methodCall
import app.morphe.patcher.opcode
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode

// The app's BBC TV feature check: it reads the `bbcFeature` string resource
// (com.google.android.feature.tv.BBC) and returns PackageManager.hasSystemFeature for it.
internal object BbcFeatureCheckFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(
        fieldAccess(name = "bbcFeature", type = "I", opcode = Opcode.SGET),
        methodCall(definingClass = "Landroid/content/pm/PackageManager;", name = "hasSystemFeature"),
        opcode(Opcode.MOVE_RESULT, MatchAfterImmediately()),
    ),
)

// Where the WebView user agent is chosen. Certified models get a generic user agent.
// Google TV boards get the app's own Google TV template with a model code:
// sabrina → P1, boreal → X2, kirkwood* → X3.
internal object WebViewUserAgentFingerprint : Fingerprint(
    name = "onCreate",
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;"),
    filters = listOf(
        methodCall(name = "checkProductModel", returnType = "Z"),
        opcode(Opcode.MOVE_RESULT, MatchAfterImmediately()),
        string("kirkwood"),
        methodCall(definingClass = "Ljava/lang/String;", name = "startsWith"),
        opcode(Opcode.MOVE_RESULT, MatchAfterImmediately()),
        string("Mozilla/5.0 (Linux; Android %s; %s Build/%s; wv-atv; mse)", StringComparisonType.STARTS_WITH),
        string("P1"),
        string("X2"),
        string("X3"),
    ),
)
