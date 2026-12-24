import ajstrick81.morphe.extension.primevideo.live.LiveFrameStats;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Host test for LiveFrameStats (#381). No device or Gradle needed:
 *   javac -d /tmp/lfs extensions/extension/src/main/java/ajstrick81/morphe/extension/primevideo/live/LiveFrameStats.java testing/LiveFrameStatsTest.java
 *   java -cp /tmp/lfs LiveFrameStatsTest
 */
public class LiveFrameStatsTest {
    static int fail = 0;
    static void ok(boolean c, String m) { System.out.println((c ? "PASS " : "FAIL ") + m); if (!c) fail++; }

    static byte[] unit(boolean annexB, byte[]... nals) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] n : nals) {
            if (annexB) { o.write(0); o.write(0); o.write(0); o.write(1); }
            else { o.write(n.length >>> 24); o.write(n.length >>> 16); o.write(n.length >>> 8); o.write(n.length); }
            o.write(n, 0, n.length);
        }
        return o.toByteArray();
    }
    static byte[] nal(int type, int len, int fill) {
        byte[] b = new byte[len];
        java.util.Arrays.fill(b, (byte) fill);
        b[0] = (byte) (type << 1); b[1] = 1;
        return b;
    }
    static byte[] sei(int payloadType, int first) {
        return new byte[] { (byte) (39 << 1), 1, (byte) payloadType, 2, (byte) first, 0x11, (byte) 0x80 };
    }
    static String find(List<String> l, String prefix) { for (String s : l) if (s.startsWith(prefix)) return s; return ""; }

    public static void main(String[] a) {
        for (boolean annexB : new boolean[] { true, false }) {
            String t = annexB ? "Annex B: " : "length-prefixed: ";
            List<String> lines = new ArrayList<>();
            LiveFrameStats s = new LiveFrameStats((x, d) -> lines.add((d ? "" : "! ") + x));
            // 30 fps doubled into 60: every second picture near-empty. Decode order swaps each pair.
            for (int i = 0; i < 2000; i++) {
                int p = i ^ 1;
                byte[] u = p == 0
                    ? unit(annexB, nal(32, 20, 5), nal(33, 40, 6), nal(34, 10, 7), sei(1, 0x70), nal(19, 9000, 9))
                    : unit(annexB, nal(1, p % 2 == 0 ? 5000 : 60, 9), nal(38, 1000, 0xff));
                s.frame(u, u.length, 1_000_000L + p * 16_667L, p == 0, false);
            }
            String sz = find(lines, "SZ pts=");
            ok(sz.contains(" n=60 ") && sz.contains("tiny5%=30 ") && sz.contains("tiny400B=30 "), t + "doubled frames show as 30 near-empty of 60");
            ok(sz.contains("sz=9000K,60,5000,60,5000"), t + "sizes are slice bytes in presentation order, filler left out");
            ok(sz.contains("filler=") && !sz.contains("filler=0 "), t + "filler is counted apart");
            ok(sz.contains("sei=1:1") && sz.contains("picStruct=7:1"), t + "SEI types and pic_struct are read");
            ok(find(lines, "! PS parameter sets first").length() > 0, t + "parameter sets are noted once");
            String dup = find(lines, "! DUP30");
            ok(dup.contains("tiny5%=30,30,30"), t + "the 30-block summary is written without a break");
            int before = lines.size();
            byte[] u = unit(annexB, nal(32, 20, 5), nal(33, 41, 6), nal(34, 10, 7), nal(19, 9000, 9));
            s.frame(u, u.length, 1_000_000L, true, true);       // clock jumps back, new encoder setup
            List<String> tail = lines.subList(before, lines.size());
            ok(find(tail, "SZ clock jump -").length() > 0 && find(tail, "SZ pts=").length() > 0, t + "a clock jump flushes what was held");
            ok(find(tail, "! PS parameter sets changed").length() > 0, t + "a parameter-set change is logged");
        }
        // The same frames must measure the same in both layouts, for every size (a 256-511
        // byte length prefix looks like a start code).
        String[] got = new String[2];
        for (int k = 0; k < 2; k++) {
            List<String> l = new ArrayList<>();
            LiveFrameStats x = new LiveFrameStats((y, d) -> l.add(y));
            for (int i = 0; i < 700; i++) { byte[] u = unit(k == 0, i == 0 ? nal(19, 9000, 9) : nal(1, 20 + i, 9)); x.frame(u, u.length, i * 16_667L, i == 0, false); }
            StringBuilder b = new StringBuilder(); for (String y : l) if (y.startsWith("SZ pts=")) b.append(y).append('\n');
            got[k] = b.toString();
        }
        ok(got[0].length() > 0 && got[0].equals(got[1]), "both layouts report identical sizes for 20-719 byte frames");
        // Real 60 fps: pictures differ in size but none is near-empty.
        List<String> lines = new ArrayList<>();
        LiveFrameStats s = new LiveFrameStats((x, d) -> lines.add(x));
        for (int i = 0; i < 200; i++) { byte[] u = unit(true, nal(1, i % 4 == 0 ? 40000 : 6000, 9)); s.frame(u, u.length, i * 16_667L, false, false); }
        ok(find(lines, "SZ pts=").contains("tiny5%=0 tiny400B=0 "), "real 60 fps: nothing near-empty");
        // Garbage must not throw.
        java.util.Random r = new java.util.Random(1);
        boolean threw = false;
        try { for (int i = 0; i < 20000; i++) { byte[] g = new byte[1 + r.nextInt(300)]; r.nextBytes(g); if (i % 2 == 0) for (int k = 0; k < g.length; k += 1 + r.nextInt(6)) g[k] = (byte) r.nextInt(4); s.frame(g, g.length, i * 16_667L, false, true); } }
        catch (Throwable x) { threw = true; x.printStackTrace(); }
        ok(!threw, "20,000 random buffers: no exception");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAILED");
        System.exit(fail == 0 ? 0 : 1);
    }
}
