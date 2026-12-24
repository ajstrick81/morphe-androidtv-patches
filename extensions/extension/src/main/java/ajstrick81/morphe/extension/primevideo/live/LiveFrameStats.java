package ajstrick81.morphe.extension.primevideo.live;

import java.util.Locale;
import java.util.TreeMap;

/**
 * Compressed-frame statistics for the Prime Video live slate diagnostics (#381).
 *
 * WHY: ads that trail a break reach the player at exactly the game's 60.00 fps
 * spacing, format and flags (logs of 2026-12-18 and 2026-12-23), so timing can't
 * tell them apart. They look like 30 fps material on screen. A 24/30 fps ad
 * carried in a 60 fps stream repeats pictures, and a repeated picture compresses
 * to almost nothing, so its frames should show up as near-empty ones. This class
 * records what is needed to check that on Amazon's real stream.
 *
 * Input is one access unit at a time, in decode order (what media3 queues to the
 * decoder). Frames are put back in presentation order and reported in blocks:
 *
 *   SZ     per 60 frames: slice bytes of every frame ("K" = keyframe), the other
 *          bytes (headers, SEI) and filler, NAL and SEI type counts.
 *   DUP30  per 30 blocks: how many of each block's frames are near-empty, so the
 *          whole game shows how often live play itself looks like that.
 *   PS     the parameter sets (VPS/SPS/PPS) changed: a different encoder or
 *          encoder setup produced what follows.
 *
 * No Android dependency, so it runs on the host: see testing/LiveFrameStatsTest.java.
 * Not thread-safe; feed it from one thread. It only reads the bytes it is given.
 */
public final class LiveFrameStats {

    /** Receives finished lines. detail=true lines are only wanted around a break. */
    public interface Sink {
        void line(String text, boolean detail);
    }

    static final int BLOCK = 60;            // frames per SZ line
    static final int REORDER = 32;          // frames held back so late B-frames sort in
    static final int DUP_BLOCKS = 30;
    static final long JUMP_BACK_US = 400_000L;   // more than any picture reordering
    static final long JUMP_AHEAD_US = 1_000_000L;
    static final int TINY_ABS = 400;        // bytes
    private static final int PS_CAP = 400;

    private final Sink sink;

    // Frames waiting to be reported, sorted by presentation time.
    private final long[] pts = new long[BLOCK + REORDER + 1];
    private final int[] size = new int[BLOCK + REORDER + 1];
    private final boolean[] key = new boolean[BLOCK + REORDER + 1];
    private int held = 0;
    private long newest = Long.MIN_VALUE;

    // Block totals, in decode order (near enough for counts).
    private final TreeMap<Integer, Integer> nals = new TreeMap<>();
    private final TreeMap<Integer, Integer> seis = new TreeMap<>();
    private final TreeMap<Integer, Integer> picStructs = new TreeMap<>();
    private long otherBytes = 0;
    private long fillerBytes = 0;
    private boolean encrypted = false;

    private final int[] dupRel = new int[DUP_BLOCKS];
    private final int[] dupAbs = new int[DUP_BLOCKS];
    private int dupN = 0;

    /** 0 = not known yet, 1 = H.264, 2 = HEVC. */
    private int codec = 0;
    /** 0 = not known yet, 1 = Annex B start codes, 2 = 4-byte lengths. */
    private int layout = 0;
    /** Checksums of the last VPS, SPS and PPS seen; a unit may carry only some of them. */
    private final int[] psOf = new int[3];
    private int psCrc = 0;
    private int psLines = 0;
    private int framesSeen = 0;

    // Results of the last parse().
    private int vcl, other, filler;
    private final int[] crc = new int[3];

    public LiveFrameStats(Sink sink) {
        this.sink = sink;
    }

    /** A new playback session. */
    public void reset() {
        held = 0;
        newest = Long.MIN_VALUE;
        clearBlock();
        dupN = 0;
        codec = 0;
        layout = 0;
        psCrc = 0;
        psOf[0] = psOf[1] = psOf[2] = 0;
        psLines = 0;
        framesSeen = 0;
    }

    /** One access unit in decode order. data[0..len) is only read. */
    public void frame(byte[] data, int len, long ptsUs, boolean isKey, boolean isEncrypted) {
        if (len <= 0) return;
        if (newest != Long.MIN_VALUE
                && (ptsUs < newest - JUMP_BACK_US || ptsUs > newest + JUMP_AHEAD_US)) {
            sink.line("SZ clock jump " + (ptsUs - newest) / 1000 + " ms at pts=" + ptsUs, true);
            while (held > 0) emit(Math.min(held, BLOCK));
            newest = Long.MIN_VALUE;
        }
        parse(data, len);
        if (framesSeen++ < 3) {
            sink.line("INPUT frame #" + framesSeen + " bytes=" + len + " key=" + isKey + " enc=" + isEncrypted
                    + " codec=" + codecName() + " layout=" + (layout == 1 ? "annexb" : layout == 2 ? "length" : "?") + " slices=" + vcl + " other=" + other + " filler=" + filler
                    + " head=" + hex(data, Math.min(len, 24)), false);
        }
        for (int i = 0; i < 3; i++) if (crc[i] != 0) psOf[i] = crc[i];
        int ps = (psOf[0] * 31 + psOf[1]) * 31 + psOf[2];
        if (ps != psCrc) {
            if (psLines++ < PS_CAP) {
                sink.line("PS parameter sets " + (psCrc == 0 ? "first " : "changed ")
                        + Integer.toHexString(psCrc) + " -> " + Integer.toHexString(ps) + " at pts=" + ptsUs, false);
            }
            psCrc = ps;
        }
        otherBytes += other;
        fillerBytes += filler;
        encrypted |= isEncrypted;

        int i = held++;
        while (i > 0 && pts[i - 1] > ptsUs) {
            pts[i] = pts[i - 1];
            size[i] = size[i - 1];
            key[i] = key[i - 1];
            i--;
        }
        pts[i] = ptsUs;
        size[i] = vcl;
        key[i] = isKey;
        if (newest == Long.MIN_VALUE || ptsUs > newest) newest = ptsUs;
        if (held == pts.length) emit(BLOCK);
    }

    private void emit(int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) sum += size[i];
        double mean = (double) sum / n;
        int rel = 0, abs = 0, keys = 0;
        StringBuilder sz = new StringBuilder(n * 6);
        for (int i = 0; i < n; i++) {
            if (size[i] < mean * 0.05) rel++;
            if (size[i] < TINY_ABS) abs++;
            if (i > 0) sz.append(',');
            sz.append(size[i]);
            if (key[i]) { sz.append('K'); keys++; }
        }
        sink.line("SZ pts=" + pts[0] + ".." + pts[n - 1] + " n=" + n + " mean=" + Math.round(mean)
                + " tiny5%=" + rel + " tiny" + TINY_ABS + "B=" + abs + " keys=" + keys
                + " other=" + otherBytes + " filler=" + fillerBytes + (encrypted ? " enc=1" : "")
                + " nal=" + counts(nals) + " sei=" + counts(seis)
                + (picStructs.isEmpty() ? "" : " picStruct=" + counts(picStructs))
                + " ps=" + Integer.toHexString(psCrc) + " sz=" + sz, true);
        System.arraycopy(pts, n, pts, 0, held - n);
        System.arraycopy(size, n, size, 0, held - n);
        System.arraycopy(key, n, key, 0, held - n);
        held -= n;
        clearBlock();
        if (n < BLOCK) return;              // a cut-short block would skew the summary
        dupRel[dupN] = rel;
        dupAbs[dupN] = abs;
        if (++dupN == DUP_BLOCKS) {
            sink.line("DUP30 to pts=" + newest + " of " + BLOCK + ": tiny5%=" + join(dupRel)
                    + " tiny" + TINY_ABS + "B=" + join(dupAbs), false);
            dupN = 0;
        }
    }

    private void clearBlock() {
        nals.clear();
        seis.clear();
        picStructs.clear();
        otherBytes = 0;
        fillerBytes = 0;
        encrypted = false;
    }

    // ── bitstream ─────────────────────────────────────────────────────────────

    private void parse(byte[] d, int len) {
        vcl = 0; other = 0; filler = 0; crc[0] = crc[1] = crc[2] = 0;
        // Decide the layout once: a length prefix of 256-511 bytes is 00 00 01 xx, which
        // on its own reads as a start code.
        if (layout == 0) layout = lengthsAddUp(d, len) ? 2 : startCode(d, 0, len) == 0 ? 1 : 0;
        if (layout == 1 && startCode(d, 0, len) == 0) {
            int s = codeEnd(d, 0);
            while (s < len) {
                int next = startCode(d, s, len);
                nal(d, s, next < 0 ? len : next);
                if (next < 0) break;
                s = codeEnd(d, next);
            }
        } else if (layout == 2 && lengthsAddUp(d, len)) {
            for (int p = 0; p < len; ) {
                int n = (int) u32(d, p);
                nal(d, p + 4, p + 4 + n);
                p += 4 + n;
            }
        } else {
            vcl = len;      // unknown layout: the whole unit is still a usable size
        }
    }

    private static boolean lengthsAddUp(byte[] d, int len) {
        int p = 0;
        while (p + 4 <= len) {
            long n = u32(d, p);
            if (n <= 0 || n > len - p - 4) return false;
            p += 4 + (int) n;
        }
        return p == len;
    }

    private void nal(byte[] d, int s, int e) {
        while (e > s && d[e - 1] == 0) e--;             // trailing_zero_8bits / next start code
        if (e - s < 2) return;
        if (codec == 0) codec = guessCodec(d[s] & 0xff);
        boolean hevc = codec != 1;
        int type = hevc ? (d[s] >> 1) & 0x3f : d[s] & 0x1f;
        bump(nals, type);
        int n = e - s;
        boolean isVcl = hevc ? type < 32 : type >= 1 && type <= 5;
        if (isVcl) {
            int end = e;                                // cabac_zero_words are padding
            while (end - s > 4 && d[end - 1] == 3 && d[end - 2] == 0 && d[end - 3] == 0) end -= 3;
            vcl += end - s;
            filler += e - end;
        } else if (type == (hevc ? 38 : 12)) {
            filler += n;
        } else {
            other += n;
            if (hevc ? type >= 32 && type <= 34 : type == 7 || type == 8) {
                int k = hevc ? type - 32 : type - 6;       // VPS SPS PPS (H.264 has no VPS)
                int c = crc[k] == 0 ? 17 : crc[k];
                for (int i = s; i < e; i++) c = c * 31 + d[i];
                crc[k] = c == 0 ? 1 : c;
            } else if (hevc ? type == 39 || type == 40 : type == 6) {
                sei(d, s + (hevc ? 2 : 1), e);
            }
        }
    }

    private void sei(byte[] d, int p, int e) {
        while (p + 2 < e) {
            int type = 0, n = 0;
            while (p < e && (d[p] & 0xff) == 0xff) { type += 255; p++; }
            if (p >= e) return;
            type += d[p++] & 0xff;
            while (p < e && (d[p] & 0xff) == 0xff) { n += 255; p++; }
            if (p >= e) return;
            n += d[p++] & 0xff;
            bump(seis, type);
            // pic_timing: the first 4 bits are pic_struct when the stream carries
            // field info (7 = frame doubling, 8 = tripling).
            if (type == 1 && codec == 2 && p < e) bump(picStructs, (d[p] & 0xff) >> 4);
            p += n;
        }
    }

    private static int guessCodec(int b) {
        switch (b) {
            case 0x40: case 0x42: case 0x44: case 0x46: case 0x4e: case 0x26: case 0x28: case 0x2a:
                return 2;                               // VPS SPS PPS AUD SEI IDR IDR CRA
            case 0x67: case 0x47: case 0x27: case 0x09: case 0x06: case 0x65:
                return 1;                               // SPS SPS SPS AUD SEI IDR
            default:
                return 0;
        }
    }

    private String codecName() {
        return codec == 2 ? "hevc" : codec == 1 ? "avc" : "?";
    }

    /** Index of the next 00 00 01 (or the 00 00 00 01 it belongs to), or -1. */
    private static int startCode(byte[] d, int from, int len) {
        for (int i = from + 2; i < len; ) {
            int b = d[i];
            if (b > 1 || b < 0) { i += 3; continue; }
            if (b == 1) {
                if (d[i - 1] == 0 && d[i - 2] == 0) {
                    int s = i - 2;
                    return s > from && d[s - 1] == 0 ? s - 1 : s;
                }
                i += 3;
                continue;
            }
            i++;
        }
        return -1;
    }

    private static int codeEnd(byte[] d, int at) {
        return d[at + 2] == 1 ? at + 3 : at + 4;
    }

    private static long u32(byte[] d, int p) {
        return ((d[p] & 0xffL) << 24) | ((d[p + 1] & 0xffL) << 16) | ((d[p + 2] & 0xffL) << 8) | (d[p + 3] & 0xffL);
    }

    // ── text ──────────────────────────────────────────────────────────────────

    private static void bump(TreeMap<Integer, Integer> m, int k) {
        Integer v = m.get(k);
        m.put(k, v == null ? 1 : v + 1);
    }

    private static String counts(TreeMap<Integer, Integer> m) {
        if (m.isEmpty()) return "-";
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<Integer, Integer> x : m.entrySet()) {
            if (b.length() > 0) b.append(',');
            b.append(x.getKey()).append(':').append(x.getValue());
        }
        return b.toString();
    }

    private static String join(int[] a) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.length; i++) { if (i > 0) b.append(','); b.append(a[i]); }
        return b.toString();
    }

    private static String hex(byte[] d, int n) {
        StringBuilder b = new StringBuilder(n * 2);
        for (int i = 0; i < n; i++) b.append(String.format(Locale.US, "%02x", d[i]));
        return b.toString();
    }
}
