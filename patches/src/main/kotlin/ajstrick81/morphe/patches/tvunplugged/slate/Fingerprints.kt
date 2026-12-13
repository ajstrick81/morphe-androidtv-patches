package ajstrick81.morphe.patches.tvunplugged.slate

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// YouTube TV (com.google.android.youtube.tvunplugged) live ad-break slate.
//
// The app is Starboard Cobalt: the YouTube TV UI is a web app drawn natively with
// GL onto the activity's window surface, and live ads are stitched into the
// stream on the server. Nothing in Java can remove them, so the patch masks them
// (overlay + mute), the same ceiling as ESPN and Prime Video live.
//
// Cobalt's Java layer (dev.cobalt.*) keeps its names, because native code calls
// it over JNI. Hooks 1 and 2 pin those names. Hook 3 is androidx's obfuscated
// activity base class, which is found in the patch from GameActivity's
// superclass, not by its R8 name (see LiveSlatePatch.kt).
// ─────────────────────────────────────────────────────────────────────────────

// Hook 1 — CobaltActivity.onCreate(Bundle). The real launcher activity
// (…tvunplugged.activity.MainActivity) extends it, so this runs once per app
// start. The extension posts its attach to the main looper, so the overlay is
// added after Cobalt's own onCreate (and its addContentView) has finished.
// Content-safe: it only adds a hidden, non-focusable SurfaceView.
object CobaltActivityOnCreateFingerprint : Fingerprint(
    definingClass = "Ldev/cobalt/coat/CobaltActivity;",
    name = "onCreate",
    returnType = "V",
    parameters = listOf("Landroid/os/Bundle;"),
)

// Hook 2 — AudioTrackBridge.write, both PCM variants. AudioTrackBridge is
// Cobalt's only Java audio path (it wraps the one android.media.AudioTrack);
// native code feeds it over JNI. On 3.83.01: `private write([BIJ)I` and
// `private write([FI)I`. While the slate is up, the extension zero-fills the
// buffer before AudioTrack sees it. The stream keeps decoding, so playback
// timing is untouched, and audio returns as soon as the slate drops.
object AudioTrackBridgeWriteBytesFingerprint : Fingerprint(
    definingClass = "Ldev/cobalt/media/AudioTrackBridge;",
    name = "write",
    returnType = "I",
    parameters = listOf("[B", "I", "J"),
)

object AudioTrackBridgeWriteFloatsFingerprint : Fingerprint(
    definingClass = "Ldev/cobalt/media/AudioTrackBridge;",
    name = "write",
    returnType = "I",
    parameters = listOf("[F", "I"),
)
