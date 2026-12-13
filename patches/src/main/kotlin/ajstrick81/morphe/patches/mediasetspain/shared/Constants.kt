package ajstrick81.morphe.patches.mediasetspain.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Mediaset Infinity España (formerly Mitele). One universal APK serves phones and
    // TVs; 7.0.21 is the newest build APKMirror lists with the leanback capability.
    // 7.2.x (e.g. 7.2.19) needs Android 12L and declares no TV support, so it's not
    // listed until someone confirms it runs on an Android TV.
    val COMPATIBILITY = Compatibility(
        name = "Mediaset Infinity España",
        packageName = "com.mitelelite",
        formFactor = FormFactor.TV,
        appIconColor = 0xB800FC,
        targets = listOf(
            // 2026-12-12 (#390): static-only. All three hooks verified in 7.0.21 smali,
            // the patch applies with the Morphe CLI and the APK builds. NOT installed or
            // played on any device (the app is Spain-only), neither armeabi-v7a nor
            // arm64. Experimental until a tester in Spain confirms no ads on VOD and live.
            AppTarget("7.0.21", isExperimental = true),
        ),
    )
}
