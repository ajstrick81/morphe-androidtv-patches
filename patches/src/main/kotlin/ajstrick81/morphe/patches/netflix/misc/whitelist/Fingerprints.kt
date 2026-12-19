package ajstrick81.morphe.patches.netflix.misc.whitelist

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

// ─────────────────────────────────────────────────────────────────────────────
// The setter for Netflix's "not on the device-idle whitelist" flag (#385).
//
// Netflix starts NetflixService from background work through a "safeStartService
// for whitelisted device" helper. On Android 8+ that background start is refused
// for an app that isn't on the device-idle (battery-optimization) allow list,
// which is the case for the clone. The helper's catch block calls this small
// static method, which writes the shared pref
//     nf_service_not_whitelisted_exception = true
// The next MainActivity.onCreate sees it, shows label_whitelisting_error
// ("This device is not optimized for Netflix (-14)") once, and clears it.
//
// Obfuscated names rotate per build (25028: o/requireContext$M1cMYXGO.M135Cu0D;
// 27249: o/setHeadersTransitionOnBackEnabled$N.MoMD214; 29005:
// o/setDescriptionViewTextColor$cancel.notify), so we anchor on the pref key.
// Three methods reference the key: this setter (Context)V, the start helper
// (Context, Intent)V and MainActivity.onCreate. The (Context)V signature picks
// the setter; it matched exactly one method in 13.0.1 25028, 13.2.2 27249 and
// 13.2.5 29005 (static check, 2026-12-19). No accessFlags: it is private static
// final today, and an exact flag match is what broke the v16 Prime Video loader.
// ─────────────────────────────────────────────────────────────────────────────
internal object NotWhitelistedFlagSetterFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    filters = listOf(string("nf_service_not_whitelisted_exception")),
)
