package ajstrick81.morphe.extension.tvunplugged.slate;

import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.util.Log;
import android.view.Surface;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Plays a short clip on an endless, seamless loop, with an optional intro played
 * once before it.
 *
 * <p>MediaPlayer's own looping seeks back to the start and flushes the decoder
 * every time the clip ends, which shows up as a hitch at each loop point on the
 * onn's Amlogic decoder. Here each track gets its own MediaCodec that is never
 * flushed: when the clip ends, its samples are fed in again with timestamps
 * shifted by one clip length, so the decoder just sees one long stream. That
 * works because every clip opens on a closed-GOP keyframe.
 *
 * <p>Video frames are released against the wall clock. Audio is decoded into a
 * streaming AudioTrack (no audio focus is requested, so the live stream behind the
 * slate keeps playing). At each loop restart, the AAC decoder's warm-up frame is
 * dropped so the sound doesn't drift or click.
 */
final class LoopPlayer {

    private static final String TAG = "MorpheYttvSlate";
    private static final long TIMEOUT_US = 10_000L;

    /**
     * A clip: an uncompressed asset or a file path. Every {@link #open} opens the
     * clip afresh, so the audio and video readers never share a file position.
     */
    static final class Source {
        final AssetManager assets;
        final String path;

        Source(AssetManager assets, String assetPath) {
            this.assets = assets;
            this.path = assetPath;
        }

        Source(String filePath) {
            this.assets = null;
            this.path = filePath;
        }

        MediaExtractor open() throws IOException {
            MediaExtractor ex = new MediaExtractor();
            if (assets != null) {
                AssetFileDescriptor afd = assets.openFd(path);
                try {
                    ex.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(),
                            afd.getLength());
                } finally {
                    afd.close();  // the extractor keeps its own duplicate
                }
            } else {
                ex.setDataSource(path);
            }
            return ex;
        }
    }

    private final Surface mSurface;
    private final Source mIntro;  // may be null
    private final Source mLoop;
    private volatile boolean mRunning;
    private Thread mVideo;
    private Thread mAudio;
    /**
     * Wall-clock time of the first video frame, set by the video thread once that
     * frame is decoded (0 until then). Audio waits for it so both start together.
     */
    private volatile long mStartNanos;
    private volatile long mFirstPtsUs = Long.MIN_VALUE;

    LoopPlayer(Surface surface, Source intro, Source loop) {
        mSurface = surface;
        mIntro = intro;
        mLoop = loop;
    }

    private final long mCreatedNanos = System.nanoTime();

    void start() {
        mRunning = true;
        mStartNanos = 0;
        mVideo = new Thread(new Runnable() {
            @Override
            public void run() {
                runTrack(true);
            }
        }, "MorpheYttvSlateVideo");
        mAudio = new Thread(new Runnable() {
            @Override
            public void run() {
                runTrack(false);
            }
        }, "MorpheYttvSlateAudio");
        mVideo.start();
        mAudio.start();
    }

    /**
     * Stops playback. Waits only for the video decoder, which must let go of the
     * surface before the next scene can use it; the audio thread winds down by itself.
     */
    void release() {
        mRunning = false;
        AudioTrack t = mTrack;
        if (t != null) {
            try {
                t.pause();  // unblocks a pending write
                t.flush();
            } catch (Exception ignored) {
            }
        }
        if (mVideo != null) {
            mVideo.interrupt();  // wake it from a frame wait
        }
        join(mVideo);
    }

    private volatile AudioTrack mTrack;

    private static void join(Thread t) {
        if (t == null) {
            return;
        }
        try {
            t.join(1500);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static int selectTrack(MediaExtractor ex, String prefix) {
        for (int i = 0; i < ex.getTrackCount(); i++) {
            String mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith(prefix)) {
                ex.selectTrack(i);
                return i;
            }
        }
        return -1;
    }

    private static boolean sameCsd(MediaFormat a, MediaFormat b) {
        for (String key : new String[] {"csd-0", "csd-1", "csd-2"}) {
            ByteBuffer x = a.containsKey(key) ? a.getByteBuffer(key) : null;
            ByteBuffer y = b.containsKey(key) ? b.getByteBuffer(key) : null;
            if (x == null && y == null) {
                continue;
            }
            if (x == null || y == null || !x.equals(y)) {
                return false;
            }
        }
        return true;
    }

    /** Queues a format's csd-0/1/2 as one codec-config buffer. */
    private static boolean queueCsd(MediaCodec codec, ByteBuffer buf, int index,
            MediaFormat format) {
        buf.clear();
        int total = 0;
        for (String key : new String[] {"csd-0", "csd-1", "csd-2"}) {
            if (!format.containsKey(key)) {
                continue;
            }
            ByteBuffer csd = format.getByteBuffer(key).duplicate();
            csd.rewind();
            if (csd.remaining() > buf.remaining()) {
                return false;
            }
            total += csd.remaining();
            buf.put(csd);
        }
        if (total == 0) {
            return false;
        }
        codec.queueInputBuffer(index, 0, total, 0, MediaCodec.BUFFER_FLAG_CODEC_CONFIG);
        return true;
    }

    private void runTrack(boolean video) {
        final String prefix = video ? "video/" : "audio/";
        MediaExtractor ex = null;
        MediaCodec codec = null;
        AudioTrack track = null;
        try {
            Source current = mIntro != null ? mIntro : mLoop;
            ex = current.open();
            int trackIndex = selectTrack(ex, prefix);
            if (trackIndex < 0) {
                if (video) {
                    Log.w(TAG, "slate clip has no video track");
                }
                return;
            }
            MediaFormat format = ex.getTrackFormat(trackIndex);
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, video ? mSurface : null, null, 0);
            codec.start();

            if (!video) {
                int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                int mask = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO
                        : AudioFormat.CHANNEL_OUT_STEREO;
                int min = AudioTrack.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT);
                track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                .build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(rate)
                                .setChannelMask(mask)
                                .build())
                        .setBufferSizeInBytes(Math.max(min, rate * channels * 2 / 4))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build();
                mTrack = track;
            }

            long offsetUs = 0;      // added to every sample time of the current pass
            long passMaxUs = 0;     // largest sample end seen in the current pass
            boolean newPass = false;
            // Audio: input times of the first frame after each restart (warm-up frames).
            Set<Long> skip = new HashSet<>();
            boolean audioStarted = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (mRunning) {
                // Feed one sample.
                int in = codec.dequeueInputBuffer(TIMEOUT_US);
                if (in >= 0) {
                    ByteBuffer buf = codec.getInputBuffer(in);
                    if (buf == null) {
                        continue;
                    }
                    int size = ex.readSampleData(buf, 0);
                    if (size < 0) {
                        // End of this pass: continue from the start, shifted by its length.
                        long dur = format.containsKey(MediaFormat.KEY_DURATION)
                                ? format.getLong(MediaFormat.KEY_DURATION) : 0;
                        offsetUs += Math.max(dur, passMaxUs);
                        passMaxUs = 0;
                        if (current != mLoop) {
                            // Intro finished: move to the loop clip.
                            ex.release();
                            current = mLoop;
                            ex = current.open();
                            trackIndex = selectTrack(ex, prefix);
                            MediaFormat next = ex.getTrackFormat(trackIndex);
                            if (video && !sameCsd(format, next)) {
                                // Different stream headers: hand the new ones to the decoder
                                // in-stream (as HLS players do) instead of restarting it.
                                if (queueCsd(codec, buf, in, next)) {
                                    Log.i(TAG, "slate hold clip headers sent in-stream");
                                    format = next;
                                    newPass = true;
                                    continue;  // `in` now carries the headers
                                }
                            }
                            format = next;
                        } else {
                            ex.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                        }
                        newPass = true;
                        // Fill the same input buffer from the new pass.
                        size = ex.readSampleData(buf, 0);
                    }
                    if (size >= 0) {
                        long t = ex.getSampleTime();
                        long pts = t + offsetUs;
                        if (newPass && !video) {
                            skip.add(pts);
                        }
                        newPass = false;
                        passMaxUs = Math.max(passMaxUs, t + (video ? 33_367L : 21_333L));
                        codec.queueInputBuffer(in, 0, size, pts, ex.getSampleFlags()
                                & MediaCodec.BUFFER_FLAG_KEY_FRAME);
                        ex.advance();
                    }
                }

                // Drain decoded output.
                int out = codec.dequeueOutputBuffer(info, TIMEOUT_US);
                if (out < 0) {
                    continue;
                }
                if (info.size == 0) {
                    codec.releaseOutputBuffer(out, false);
                    continue;
                }
                if (video) {
                    long now = System.nanoTime();
                    if (mStartNanos == 0) {
                        // Anchor the clock on the first decoded frame, so startup time
                        // doesn't make the opening frames late.
                        mFirstPtsUs = info.presentationTimeUs;
                        mStartNanos = now + 40_000_000L;
                        Log.i(TAG, "slate first frame after "
                                + (now - mCreatedNanos) / 1_000_000L + " ms");
                    }
                    long due = mStartNanos + (info.presentationTimeUs - mFirstPtsUs) * 1000L;
                    if (due < now - 25_000_000L) {
                        // Running late (busy decoder): slide the clock instead of rushing
                        // frames out, which looks like jitter.
                        mStartNanos += now - due;
                        due = now;
                    }
                    // Hold the frame until shortly before it's due, then let the display
                    // show it on time.
                    long wait = due - System.nanoTime() - 20_000_000L;
                    if (wait > 0) {
                        sleepNanos(wait);
                    }
                    if (!mRunning) {
                        codec.releaseOutputBuffer(out, false);
                        break;
                    }
                    codec.releaseOutputBuffer(out, due);
                } else {
                    if (skip.remove(info.presentationTimeUs)) {
                        codec.releaseOutputBuffer(out, false);
                        continue;
                    }
                    if (!audioStarted) {
                        // Wait for the first video frame, then start at the matching time.
                        while (mRunning && mStartNanos == 0) {
                            sleepNanos(5_000_000L);
                        }
                        if (!mRunning) {
                            codec.releaseOutputBuffer(out, false);
                            break;
                        }
                        long due = mStartNanos
                                + (info.presentationTimeUs - mFirstPtsUs) * 1000L;
                        long wait = due - System.nanoTime();
                        if (wait > 0) {
                            sleepNanos(wait);
                        }
                        track.play();
                        audioStarted = true;
                    }
                    ByteBuffer pcm = codec.getOutputBuffer(out);
                    if (pcm != null) {
                        pcm.position(info.offset);
                        pcm.limit(info.offset + info.size);
                        // Blocking write paces the audio thread.
                        while (pcm.hasRemaining() && mRunning) {
                            if (track.write(pcm, pcm.remaining(), AudioTrack.WRITE_BLOCKING) < 0) {
                                break;
                            }
                        }
                    }
                    codec.releaseOutputBuffer(out, false);
                }
            }
        } catch (Exception e) {
            if (mRunning) {
                Log.w(TAG, "slate " + (video ? "video" : "audio") + " loop failed", e);
            }
        } finally {
            if (codec != null) {
                try {
                    codec.stop();
                } catch (Exception ignored) {
                }
                codec.release();
            }
            if (ex != null) {
                ex.release();
            }
            if (track != null) {
                try {
                    track.stop();
                } catch (Exception ignored) {
                }
                track.release();
            }
        }
    }

    private static void sleepNanos(long nanos) {
        try {
            Thread.sleep(nanos / 1_000_000L, (int) (nanos % 1_000_000L));
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
