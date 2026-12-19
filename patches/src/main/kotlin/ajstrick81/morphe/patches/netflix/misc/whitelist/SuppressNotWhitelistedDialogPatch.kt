package ajstrick81.morphe.patches.netflix.misc.whitelist

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import ajstrick81.morphe.patches.netflix.shared.Constants

// ─────────────────────────────────────────────────────────────────────────────
// Stop the clone's "This device is not optimized for Netflix (-14)" dialog (#385).
//
// After a reboot, the clone's boot-time work (BootCompleteReceiver, WorkManager's
// RescheduleReceiver, the DET token job) tries to start NetflixService in the
// background. Android refuses because the clone isn't on the device-idle allow
// list, and Netflix records that in a flag that shows -14 once on the next launch.
// Pressing OK already lets the app carry on normally; the dialog is the only
// symptom. Diagnosed by willster78 in #385; see
// docs/analysis/netflix/2026-12_minus14-and-13.2.5-recon.md.
//
// The setter's whole job is "write flag = true, build the message", and its
// non-error outcome is simply not having run, so `return-void` at index 0 is a
// no-op on every other path. What this does NOT do: the background start is
// still refused, exactly as it is today. Nothing new runs in the background and
// the clone isn't added to any allow list, so there's no memory cost (unlike the
// `dumpsys deviceidle whitelist` workaround, which keeps the boot process alive).
//
// Device-tested 2026-12-19 by forumaster on a Fire TV Stick 4K Max (AFTKA, Fire OS
// 7.7.1.3), 13.0.1 build 25028: the forced DET job and a real reboot both still
// logged the refusal, and neither showed -14 (a control APK did). Opt-in, per the
// repo rule that changes beyond ad removal stay opt-in.
// ─────────────────────────────────────────────────────────────────────────────
@Suppress("unused")
val suppressNotWhitelistedDialogPatch = bytecodePatch(
    name = "Suppress Netflix -14 dialog",
    description = "Stops the \"This device is not optimized for Netflix (-14)\" message the " +
        "clone shows once after a reboot. It comes from the clone not being on Android's " +
        "battery-optimization allow list, not from a device check, and pressing OK already " +
        "lets Netflix carry on. Only the message is removed; nothing extra runs in the background. Opt-in.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)

    execute {
        NotWhitelistedFlagSetterFingerprint.method.addInstructions(0, "return-void")
    }
}
