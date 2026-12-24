package ajstrick81.morphe.patches.netflix.misc.signature

import ajstrick81.morphe.patches.netflix.misc.security.disableCertCheckPatch
import ajstrick81.morphe.patches.netflix.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private const val EXTENSION_CLASS =
    "Lajstrick81/morphe/extension/netflix/signature/NetflixSignature;"

// ─────────────────────────────────────────────────────────────────────────────
// Run patched Netflix as com.netflix.ninja, without the clone.
//
// Two things force the clone. This patch removes the second one only:
//   1. Android won't install over an app signed with another key, so stock Netflix must
//      be fully uninstalled first. Impossible without root where Netflix is part of the
//      system image (onn). No patch can change that.
//   2. libnetflix.so (RJni_SignatureCheck.cpp) asks Android for the certificate of
//      "com.netflix.ninja" and compares hash = 7, then hash * 31 + byte (64-bit) with
//      0x781a5603151bc894. The clone passes because that question is answered by the stock
//      app. Under the original name the answer is the user's own key: no match, and
//      nativeGibbonStartup returns without starting the engine (13.2.2 build 27249:
//      check 0xd70dc, caller 0xccd58). Read from the binary, 2026-12-24.
//
// NetflixSignature answers that question inside the app with Netflix's public
// certificate, so nothing in the native library is edited and there are no per-version
// addresses. 13.2.3+ ships libnetflix.so encrypted; whether it still asks the same
// question can't be read there, only tested.
//
// Turn off "Clone Netflix" with this. With both on the result is still a clone.
// ─────────────────────────────────────────────────────────────────────────────
@Suppress("unused")
val keepOriginalPackagePatch = bytecodePatch(
    name = "Run Netflix without the clone",
    description = "Experimental. Lets the patched Netflix start under its original package name. " +
        "Turn OFF \"Clone Netflix\" when you use this. Only for TVs where stock Netflix can be " +
        "fully uninstalled: Android won't install this over the stock app, and on TVs where " +
        "Netflix is built in (such as Onn) the clone is still needed. Answers Netflix's own " +
        "signature check inside the app with Netflix's public certificate. Opt-in.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)

    // The Java-side signing check would close the app before the native one is reached.
    dependsOn(disableCertCheckPatch)

    extendWith("extensions/extension.mpe")

    execute {
        NetflixApplicationConstructorFingerprint.method.addInstructions(
            0,
            "invoke-static {}, $EXTENSION_CLASS->install()V",
        )
    }
}
