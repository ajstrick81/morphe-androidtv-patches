package ajstrick81.morphe.patches.primevideo.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY = Compatibility(
        name = "Prime Video Android TV",
        packageName = "com.amazon.amazonvideo.livingroom",
        formFactor = FormFactor.TV,
        appIconColor = 0x177BCE,
        // Target strings must equal the APK's ACTUAL versionName or Morphe
        // Manager flags the download as a version mismatch. All three below were
        // read straight out of each bundle's base.apk AndroidManifest.xml.
        //
        // "6.23.23+v15.5.0.70-armv7a" is the longest-validated STABLE target and
        // what the announcement recommends.
        //
        // "6.24.7+v16.0.0.332-allAbis" is STABLE as of 2026-11-23: the maintainer
        // has run it as a daily driver for weeks with ads suppressed and no
        // issues. "6.24.13+v16.0.1.93-allAbis" stays EXPERIMENTAL
        // (isExperimental=true surfaces a "proceed with caution" flag in
        // Manager) until it gets a device pass. Why v16 works at all: the ad
        // strip is a GOT/PLT import hook on libignite's memcpy/memmove slots, so
        // it never depended on the Java ad surface v16 deleted. Those import
        // slots are unchanged across all three builds (R_ARM_JUMP_SLOT for
        // memcpy, memmove, __memcpy_chk, __memmove_chk, memset, __memset_chk;
        // libignite.so 15.68 MB -> 16.35 MB -> 16.38 MB), and
        // Lcom/amazon/primevideo/PrimeVideoApplication; is still the manifest's
        // android:name, so ApplicationOnCreateFingerprint still resolves.
        //
        // History: until 2026-11-07 the loader could not even fire on v16:
        // ApplicationOnCreateFingerprint pinned accessFlags=[PUBLIC] while v16's
        // onCreate is `public final`, and Morphe compares accessFlags with exact
        // integer equality, so the fingerprint silently failed to resolve and
        // libpvhook was never loaded. Dropping accessFlags (see Fingerprints.kt)
        // is what makes the strip reachable on v16 at all.
        //   6.24.7+v16.0.0.332-allAbis   — device-confirmed after that fix
        //     (maintainer's daily use, weeks, no issues).
        //   6.24.13+v16.0.1.93-allAbis   — same import slots and anchor as
        //     6.24.7 (libignite +27 KB); not yet run on a device.
        //   6.24.15+v16.0.1.422-allAbis  — added 2026-12-11 from static checks
        //     only, EXPERIMENTAL: the loader anchor resolves (seam-map check: OK;
        //     the four v15 Java hooks are absent as on every v16 build), and the
        //     six import slots are present as plain R_ARM_JUMP_SLOT /
        //     R_AARCH64_JUMP_SLOT entries in both ABIs. libignite grew to
        //     18.10 MB (v7a) / 23.24 MB (arm64).
        //
        // The v16 mid-roll kill (the chapteringAdBreak parser patch in
        // libpvhook) used to be pinned to 6.24.7 armeabi-v7a's address, so on
        // 6.24.13/6.24.15 it skipped with a prologue mismatch, and arm64 never
        // had it. It now locates the parser at runtime by its shape on both
        // ABIs (6.24.15: v7a +0xf2dc3c, arm64 +0x134e4e8, host-tested against
        // both libraries). jipjan (PR #384) found the same two addresses
        // independently and ran a 6.24.15 build patched at +0xf2dc3c on a Google
        // TV Streamer (Android 14, armeabi-v7a, non-clone): parser neutralized,
        // PVKILL strip active, no ads or crash in ~35 s of playback. That was
        // their pinned-offset build, not this scan. Verify on a device: `inline: chapteringAdBreak parser
        // located at +0x...` followed by `... neutralized ...` in PVNativeHook.
        // Verify with logcat: PVNativeHook lines present at all (hook loaded),
        // then PVKILL / rego_* heartbeat counters moving at an ad break.
        //
        // The v16 bundles are allAbis (arm64-v8a + armeabi-v7a);
        // bundleNativeHookPatch ships libpvhook.so for both ABIs, so a 64-bit
        // install gets its own hook.
        targets = listOf(
            AppTarget("6.23.23+v15.5.0.70-armv7a"),
            AppTarget("6.24.7+v16.0.0.332-allAbis"),
            AppTarget("6.24.13+v16.0.1.93-allAbis", isExperimental = true),
            AppTarget("6.24.15+v16.0.1.422-allAbis", isExperimental = true),
        )
    )

    // "Prime Video live commercial-break slate" only. Its hook points were read
    // from 6.24.15's smali on 2026-12-11 (MainActivity onStart/onStop,
    // MediaPipelineBackendEngine init/setProperty/shutdown/destroy, media3
    // MediaCodecVideoRenderer.processOutputBuffer). Device-tested 2026-12-11 on
    // the onn 4K Plus (armeabi-v7a) during a live NBA game (stock package, not
    // a clone): the slate covered and muted each break, entering 0.24-0.57 s
    // after the decoder's ad edge and lifting ~1 s after the game resumed.
    // EXPERIMENTAL until other TVs report. Not verified: clone installs, 50 Hz
    // regions, arm64 (the hooks are Java, so the ABI shouldn't matter), and
    // older v16 builds (left off until someone checks the same hooks there).
    val LIVE_SLATE_COMPATIBILITY = Compatibility(
        name = "Prime Video Android TV",
        packageName = "com.amazon.amazonvideo.livingroom",
        formFactor = FormFactor.TV,
        appIconColor = 0x177BCE,
        targets = listOf(
            AppTarget("6.24.15+v16.0.1.422-allAbis", isExperimental = true),
        )
    )
}
