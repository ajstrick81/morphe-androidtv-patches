package ajstrick81.morphe.patches.tvunplugged.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

// YouTube TV, the paid live-TV service (com.google.android.youtube.tvunplugged).
// Not the same app as `youtubetv/`, which patches YouTube's leanback app
// (com.google.android.youtube.tv). This one runs on Starboard Cobalt.
object Constants {
    val COMPATIBILITY = Compatibility(
        name = "YouTube TV (Android TV)",
        packageName = "com.google.android.youtube.tvunplugged",
        formFactor = FormFactor.TV,
        appIconColor = 0xFF0000,
        targets = listOf(
            // 3.83.01 (experimental): device-tested 2026-12-13 on an onn 4K Plus
            // (armeabi-v7a), patched from the Play Store build. Verified over live TV:
            // slate up/down by OK-hold, channel muted, 4K HEVC slate decoding alongside
            // the live stream, seamless loops, Sunrise intro -> hold, scene tiles and
            // switching (~0.2 s), scene remembered. Not verified: other devices, and
            // there's no automatic break trigger yet (manual only).
            AppTarget("3.83.01", isExperimental = true),
        ),
    )
}
