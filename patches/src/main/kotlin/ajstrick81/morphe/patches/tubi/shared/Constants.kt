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
        targets = listOf(AppTarget("10.40.5000"))
    )
}
