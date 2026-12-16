package ajstrick81.morphe.patches.mediasetspain.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    // Mediaset Infinity España TV (launcher name "MediasetInfinity"), the Android TV /
    // Fire TV app. It is a separate app from the phone/tablet app com.mitelelite (#390).
    // From 8.x it is the same WebView shell as the Italian app (it.mediaset.infinitytv),
    // built for the Spain tenant; it requires android.software.leanback. Google Play
    // (Android TV) and the Amazon Appstore (Fire TV) ship different flavors under this
    // package: 8.1.19 is the Android TV build, 8.1.20 the Fire TV build.
    val COMPATIBILITY = Compatibility(
        name = "Mediaset Infinity España TV",
        packageName = "tv.accedo.mitele_xdk",
        formFactor = FormFactor.TV,
        appIconColor = 0xB800FC,
        targets = listOf(
            // 2026-12-16 (#390): the Fire TV build (firetvEspProd flavor, versionCode
            // 26072015), pulled by @AlbertoMPC from his Fire TV, a single APK. Same
            // shell and the same Spain web app (firetv path, same remote config) as
            // 8.1.19. It adds a second WebViewClient (a one-time storage migration
            // client), so the fingerprint now also requires shouldOverrideUrlLoading.
            // Static-only: not installed or played on a device yet.
            AppTarget("8.1.20", isExperimental = true),
            // 2026-12-16 (#390): the Android TV build (Play Store, versionCode
            // 26071618), pulled by @AlbertoMPC from his Xiaomi TV Box. Field-tested by
            // him on that box with v1.69.1: no ads on demand. A pre-roll still played
            // before live Telecinco (and Cuatro when signed in) and was gone after a
            // reboot; most likely stitched into those channels' DAI streams on the
            // server, not confirmed yet. Experimental until live is understood.
            //
            // 2.15.1 (the old native "MiTele" app) was dropped: it no longer starts
            // (stuck on the loading screen, #390).
            AppTarget("8.1.19", isExperimental = true),
        ),
    )
}
