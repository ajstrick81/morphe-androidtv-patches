package ajstrick81.morphe.patches.tubi.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "Tubi Android TV",
        packageName = "com.tubitv",
        formFactor = FormFactor.TV,
        appIconColor = 0xE9181C,
        targets = listOf(
            // 10.49.5000 (experimental, versionCode 1077): not device-tested yet. R8
            // renamed most anchors, so its hooks are matched by shape
            // (ads/FingerprintsByShape.kt). Not verified: pre-rolls, mid-roll cue
            // points, single and rotating pause ads, live channels. This build needs
            // Android 10, so Fire OS 7 and older TVs stay on 10.40.5000.
            AppTarget("10.49.5000", minSdk = 29, isExperimental = true),
            AppTarget("10.40.5000"),
        )
    )
}
