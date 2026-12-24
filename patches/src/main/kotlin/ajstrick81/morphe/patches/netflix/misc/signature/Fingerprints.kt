package ajstrick81.morphe.patches.netflix.misc.signature

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

// The constructor of Netflix's Application class: the first app code to run, before
// attachBaseContext and before any content provider. Present with the same shape
// (no parameters, two registers) in 13.0.1 build 25028, 13.2.2 build 27249 and
// 13.2.5 build 29005.
object NetflixApplicationConstructorFingerprint : Fingerprint(
    definingClass = "Lcom/netflix/ninja/NetflixApplication;",
    name = "<init>",
    parameters = emptyList(),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
)
