package ajstrick81.morphe.patches.xbox.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Xbox (cloud gaming) for Fire TV. Microsoft's phone apps are separate packages and
    // are not covered.
    val COMPATIBILITY = Compatibility(
        name = "Xbox Fire TV",
        packageName = "gamepass.fire.tv",
        formFactor = FormFactor.TV,
        appIconColor = 0x107C10,
        // 3.3.1 (versionCode 30000136, single universal APK from APKMirror): hook checked
        // against the dex, detector checked in desktop Chromium with mock pages. NOT yet
        // run on a device, and no real ad pod has been captured.
        targets = listOf(AppTarget("3.3.1", isExperimental = true)),
    )
}
