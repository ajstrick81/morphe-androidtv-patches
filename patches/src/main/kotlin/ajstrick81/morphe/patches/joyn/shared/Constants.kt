package ajstrick81.morphe.patches.joyn.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "Joyn Android TV",
        packageName = "de.prosiebensat1digital.seventv",
        formFactor = FormFactor.TV,
        appIconColor = 0x000000,
        // AppTarget matches versionName verbatim, including the -ATV build suffix.
        // Experimental: installs and opens on an onn 4K Plus, but playback has not been
        // tested (needs a Joyn account and a German IP).
        targets = listOf(AppTarget("6.5.2-ATV-605282491", isExperimental = true)),
    )
}
