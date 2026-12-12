package ajstrick81.morphe.patches.primevideo.live

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Live-sports slate hooks (Prime Video 6.24.15+v16.0.1.422, read from smali
// 2026-12-11). Four of the five anchors are un-obfuscated Amazon classes; the
// frame hook is media3 code R8 renamed, so it is matched by shape + a trace
// string media3 keeps.
// ─────────────────────────────────────────────────────────────────────────────

// Hook L1 — slate host. com.amazon.ignitionshared.MainActivity is the app's
// single activity (Ignite UI on a SurfaceView; the video SurfaceView uses
// setZOrderMediaOverlay, which stays behind the window, so a View added to
// android.R.id.content draws over the picture). It overrides onStart/onStop
// (no onResume/onPause), so the slate registers there.
internal object MainActivityOnStartFingerprint : Fingerprint(
    definingClass = "Lcom/amazon/ignitionshared/MainActivity;",
    name = "onStart",
    parameters = emptyList(),
    returnType = "V",
)

internal object MainActivityOnStopFingerprint : Fingerprint(
    definingClass = "Lcom/amazon/ignitionshared/MainActivity;",
    name = "onStop",
    parameters = emptyList(),
    returnType = "V",
)

// Hook L2 — the playback engine. MediaPipelineBackendEngine is the Java side of
// PV's native media pipeline: native calls init/setProperty/shutdown/destroy by
// name over JNI, so these names survive R8. One engine per playback session;
// on 2026-12-11 one engine (one ExoPlayer, AndroidXMedia3/1.3.1) played the
// whole NBA game.
private const val ENGINE = "Lcom/amazon/livingroom/mediapipelinebackend/MediaPipelineBackendEngine;"

internal object EngineInitFingerprint : Fingerprint(
    definingClass = ENGINE,
    name = "init",
    parameters = listOf("J"),
    returnType = "I",
)

// setProperty("audioVolume", "<float>") parses the value into the engine and
// posts setAudioVolumeOnPlayer -> ExoPlayer.setVolume. Rewriting the value here
// is the player's own mute, the way the ESPN slate mutes the DMP player.
internal object EngineSetPropertyFingerprint : Fingerprint(
    definingClass = ENGINE,
    name = "setProperty",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"),
    returnType = "I",
)

internal object EngineShutdownFingerprint : Fingerprint(
    definingClass = ENGINE,
    name = "shutdown",
    parameters = emptyList(),
    returnType = "I",
)

internal object EngineDestroyFingerprint : Fingerprint(
    definingClass = ENGINE,
    name = "destroy",
    parameters = emptyList(),
    returnType = "I",
)

// Hook L3 — frame cadence. media3 1.3.1 MediaCodecVideoRenderer
// .processOutputBuffer(long positionUs, long elapsedRealtimeUs,
// MediaCodecAdapter codec, ByteBuffer buffer, int bufferIndex, int bufferFlags,
// int sampleCount, long bufferPresentationTimeUs, boolean isDecodeOnlyBuffer,
// boolean isLastBuffer, Format format): boolean. On 6.24.15 it is
// Lj1/j;->h0(JJLc1/k;Ljava/nio/ByteBuffer;IIIJZZLq0/p;)Z. Every decoded video
// buffer passes through it (rendered, skipped or dropped), so the presentation
// time in p10/p11 gives the stream's true frame spacing even when the TV drops
// frames. The audio renderer's processOutputBuffer has the same shape but not
// the "dropVideoBuffer" trace string, which only this method contains (one
// match in the dex). PV's own renderer subclass (Lm5/s0;) does not override it.
// Live is non-tunneled on coffey (AudioTrack tunneling=false, C2VdecComponent
// no-tunnel), so this path is the one live frames take.
internal object VideoProcessOutputBufferFingerprint : Fingerprint(
    returnType = "Z",
    strings = listOf("dropVideoBuffer"),
    custom = { method, _ ->
        val p = method.parameterTypes.map { it.toString() }
        method.implementation != null &&
            p.size == 11 &&
            p[0] == "J" && p[1] == "J" && p[2].startsWith("L") &&
            p[3] == "Ljava/nio/ByteBuffer;" &&
            p[4] == "I" && p[5] == "I" && p[6] == "I" &&
            p[7] == "J" && p[8] == "Z" && p[9] == "Z" && p[10].startsWith("L")
    },
)
