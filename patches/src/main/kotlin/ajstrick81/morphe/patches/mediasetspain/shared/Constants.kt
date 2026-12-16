package ajstrick81.morphe.patches.mediasetspain.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Mediaset Infinity España TV (launcher name "MediasetInfinity"), the Android TV /
    // Fire TV app. It is a separate app from the phone/tablet app com.mitelelite (#390).
    // From 8.x it is the same WebView shell as the Italian app (it.mediaset.infinitytv),
    // built for the Spain tenant; it requires android.software.leanback.
    val COMPATIBILITY = Compatibility(
        name = "Mediaset Infinity España TV",
        packageName = "tv.accedo.mitele_xdk",
        formFactor = FormFactor.TV,
        appIconColor = 0xB800FC,
        targets = listOf(
            // 2026-12-16 (#390): static-only. APK pulled by @AlbertoMPC from his Xiaomi
            // TV Box (Play Store build, versionCode 26071618). The shouldInterceptRequest
            // seam and the Spain web app's ad hosts were checked; NOT installed or played
            // on any device yet (the app only streams in Spain). Experimental until he
            // confirms no ads on VOD, live and at launch on the Xiaomi box and Fire TV.
            //
            // 2.15.1 (the old native "MiTele" app) was dropped: it no longer starts
            // (stuck on the loading screen, #390).
            AppTarget("8.1.19", isExperimental = true),
        ),
    )
}
