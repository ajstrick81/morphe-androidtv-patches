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
            // Added 2026-12-19 for #404: Peacock's servers now refuse older
            // builds (#273). willster78 ran Skip ads on it with -f (Fire TV
            // Cube 3rd gen): no failed fingerprints, an episode played ad-free.
            // Layer 8 removes psfSgaiModule on this build (no FreeWheel module).
            AppTarget("7.11.200", isExperimental = true),
        )
    )
}
