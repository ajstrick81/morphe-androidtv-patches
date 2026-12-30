package ajstrick81.morphe.patches.channel4.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Channel 4 for Android TV (leanback only). The phone app uses the SAME package name
    // with its own version line (9.x) and unrelated code, so the version target is what
    // keeps this patch off it.
    val COMPATIBILITY = Compatibility(
        name = "Channel 4 Android TV",
        packageName = "com.channel4.ondemand",
        formFactor = FormFactor.TV,
        appIconColor = 0xAAFF88,
        targets = listOf(
            // 2026-12-28: versionCode 103, the newest Android TV build on APKMirror
            // (uploaded 2024-12-10). Not played on a device yet: Channel 4 only streams in
            // the UK and Ireland. Checked off-device only: the patch applies with Morphe
            // CLI, and Channel 4's own ad module (web app 26.2.0) returns zero ads when
            // given this patch's reply. See docs/analysis/channel4/README.md.
            AppTarget("1.0.3", isExperimental = true),
        ),
    )
}
