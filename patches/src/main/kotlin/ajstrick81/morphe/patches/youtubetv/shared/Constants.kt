package ajstrick81.morphe.patches.youtubetv.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "YouTube (Android TV)",
        packageName = "com.google.android.youtube.tv",
        formFactor = FormFactor.TV,
        appIconColor = 0xFF0000,
        targets = listOf(
            // Contributor-tested on a MiTV-AFMU0 (Android 14, armeabi-v7a).
            AppTarget("7.31.300", isExperimental = true),
            // Checked statically only, never run on a device. Keep it experimental while
            // 7.31.300 is, or Morphe Manager recommends this build instead.
            AppTarget("7.05.301", isExperimental = true),
        )
    )
}
