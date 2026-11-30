package ajstrick81.morphe.patches.peacock.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "Peacock TV Android TV",
        packageName = "com.peacocktv.peacockandroid",
        formFactor = FormFactor.TV,
        appIconColor = 0x000000,
        targets = listOf(
            AppTarget("7.8.100"),
            AppTarget("7.10.102"),
        )
    )
}
