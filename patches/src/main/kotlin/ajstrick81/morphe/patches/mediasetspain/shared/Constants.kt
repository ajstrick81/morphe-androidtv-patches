package ajstrick81.morphe.patches.mediasetspain.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Mediaset Infinity España TV (launcher name "MiTele"), the Android TV / Fire TV app.
    // It is a separate app from the phone/tablet app com.mitelelite, which an earlier
    // patch targeted by mistake (#390). This package has a LEANBACK_LAUNCHER activity and
    // the Amazon Fire TV permission, so one build serves Google TV and Fire TV.
    val COMPATIBILITY = Compatibility(
        name = "Mediaset Infinity España TV",
        packageName = "tv.accedo.mitele_xdk",
        formFactor = FormFactor.TV,
        appIconColor = 0xB800FC,
        targets = listOf(
            // 2026-12-13 (#390): static-only. All four hooks verified in the 2.15.1
            // (versionCode 597) smali. NOT installed or played on any device yet (the app
            // only streams in Spain). Experimental until the reporter (Fire TV and Xiaomi
            // TV Box, Spain) confirms no ads on VOD, live and at launch.
            AppTarget("2.15.1", isExperimental = true),
        ),
    )
}
