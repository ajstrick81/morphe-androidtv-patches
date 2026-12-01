package ajstrick81.morphe.patches.bbciplayer.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "BBC iPlayer (Android TV)",
        packageName = "bbc.iplayer.android",
        formFactor = FormFactor.TV,
        appIconColor = 0xFF4C98,
        targets = listOf(
            AppTarget(
                "1.0.1",
                101,
                isExperimental = true,
                minSdk = 31,
                description = "Use rushiranpise/helper-for-morphe (7.2.0 or newer) if you can't download the APK.",
            ),
        ),
    )
}
