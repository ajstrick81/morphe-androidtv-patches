package ajstrick81.morphe.patches.ziggo.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "Ziggo GO TV Android TV",
        packageName = "com.ziggo.tv",
        formFactor = FormFactor.TV,
        appIconColor = 0xFF6000,
        targets = listOf(
            // 5.31.15512 (versionCode 33051), 2026-12-24. Static analysis only: NOT
            // run on any device, on either ABI. The app only works on Ziggo's own
            // network, so it needs a tester with a Ziggo connection. The native edits
            // cover armeabi-v7a and arm64-v8a. See docs/analysis/ziggo/.
            AppTarget("5.31.15512", isExperimental = true),
        ),
    )
}
