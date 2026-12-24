import ajstrick81.morphe.extension.primevideo.live.LiveBreakEnd;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Host test for LiveBreakEnd (#381). No device or Gradle needed:
 *   javac -d /tmp/lbe extensions/extension/src/main/java/ajstrick81/morphe/extension/primevideo/live/LiveBreakEnd.java testing/LiveBreakEndTest.java
 *   java -cp /tmp/lbe LiveBreakEndTest
 * With a slate log from a diagnostic build (the SZ lines), it replays the real frame
 * sizes and prints when the slate would have lifted after each break:
 *   java -cp /tmp/lbe LiveBreakEndTest log.txt
 */
public class LiveBreakEndTest {
    static int fail = 0;
    static void ok(boolean c, String m) { System.out.println((c ? "PASS " : "FAIL ") + m); if (!c) fail++; }

    static final long HOLD = 500_000L;

    /** The slate helper's 60/30 bookkeeping around LiveBreakEnd. */
    static class Player {
        final LiveBreakEnd end = new LiveBreakEnd();
        long prev = Long.MIN_VALUE, fast = 0, slow = 0;
        boolean inBreak = false;
        LiveBreakEnd.Step last = LiveBreakEnd.Step.NONE;

        LiveBreakEnd.Step out(long pts) {
            LiveBreakEnd.Step s = LiveBreakEnd.Step.NONE;
            long d = prev == Long.MIN_VALUE ? 0 : pts - prev;
            boolean first = prev == Long.MIN_VALUE;
            prev = pts;
            if (first) return s;
            if (d <= 0 || d > 250_000) { fast = slow = 0; end.jumped(pts); return s; }
            if (d >= 15_000 && d <= 18_500) { fast += d; slow = 0; }
            else if (d >= 30_000 && d <= 37_000) { slow += d; fast = 0; }
            end.shown(pts, d, slow);
            if (!inBreak && slow >= HOLD) inBreak = true;
            else if (inBreak) {
                s = end.step(d, fast, slow, HOLD);
                if (s == LiveBreakEnd.Step.LIFT) inBreak = false;
            }
            return s;
        }
    }

    static long t;                                  // stream clock of the synthetic player
    static final List<Long> late = new ArrayList<>();

    /** Plays seconds of video with B-frame reordering; returns the time of the lift, or -1. */
    static long play(Player p, double seconds, int fps, int tinyEvery, boolean feedSizes) {
        long lift = -1;
        long step = 1_000_000L / fps;
        int n = (int) Math.round(seconds * fps);
        for (int i = 0; i < n; i += 2) {
            for (int k : new int[] { 1, 0 }) {        // decode order swaps each pair
                int j = i + k;
                int size = tinyEvery > 0 && j % tinyEvery == tinyEvery - 1 ? 700 : j % 4 == 0 ? 45_000 : 5_000 + (j * 37 % 9_000);
                if (feedSizes) p.end.queued(t + (j + 1) * step, size);
            }
            for (int k = 0; k < 2; k++) late.add(t + (i + k + 1) * step);
            while (late.size() > 12) {                // the decoder is 12 frames behind its input
                long pts = late.remove(0);
                p.last = p.out(pts);
                if (p.last == LiveBreakEnd.Step.LIFT && lift < 0) lift = pts;
            }
        }
        t += n * step;
        return lift;
    }
    static Player game() { late.clear(); t = 1_000_000L; Player p = new Player(); play(p, 20, 60, 0, true); return p; }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { replay(a[0]); return; }

        Player p = game();
        ok(!p.inBreak, "game: no break");
        play(p, 60, 30, 0, true);
        ok(p.inBreak, "30 fps ads: break on");
        long edge = t, lift = play(p, 30, 60, 0, true);
        ok(lift > 0 && lift - edge >= 1_200_000 && lift - edge < 1_400_000, "clean end: lifts " + (lift - edge) / 1000 + " ms after the game is back");

        p = game();
        play(p, 60, 30, 0, true);
        lift = play(p, 15, 60, 40, true);             // a near-empty frame every 0.67 s
        ok(lift < 0 && p.inBreak, "one trailing 60 fps ad stays covered");
        lift = play(p, 15, 60, 40, true);
        ok(lift < 0 && p.inBreak, "so does a second one");
        edge = t; lift = play(p, 30, 60, 0, true);
        // 1.25 s counts from the ad's last repeated frame, up to 0.67 s before its end here.
        ok(lift - edge >= 550_000 && lift - edge < 1_300_000, "and it lifts " + (lift - edge) / 1000 + " ms after the last");

        p = game();
        play(p, 60, 30, 0, true);
        edge = t; lift = play(p, 60, 60, 40, true);
        ok(lift - edge > 35_000_000 && lift - edge < 36_000_000, "it never waits longer than 35 s: lifted after " + (lift - edge) / 1000 + " ms");

        p = game();
        play(p, 60, 30, 0, true);
        play(p, 5, 60, 40, true);
        lift = play(p, 30, 30, 0, true);
        ok(lift < 0 && p.inBreak, "30 fps ads after a 60 fps one: the break goes on");
        edge = t; lift = play(p, 10, 60, 0, true);
        ok(lift > edge && lift - edge < 1_400_000, "and ends normally");

        late.clear(); t = 1_000_000L; p = new Player();
        play(p, 20, 60, 0, false);
        play(p, 60, 30, 0, false);
        edge = t; lift = play(p, 10, 60, 0, false);
        ok(lift - edge >= 580_000 && lift - edge < 700_000, "no frame sizes: lifts on spacing alone, after " + (lift - edge) / 1000 + " ms");

        p = game();
        play(p, 60, 30, 0, true);
        t -= 5_000_000L; late.clear();                 // the clock jumps back as the game returns
        edge = t; lift = play(p, 10, 60, 0, true);
        ok(lift > edge && lift - edge < 1_500_000, "clock jump at the end: lifts after " + (lift - edge) / 1000 + " ms");

        java.util.Random r = new java.util.Random(1);
        boolean threw = false;
        try {
            LiveBreakEnd e = new LiveBreakEnd();
            for (int i = 0; i < 200_000; i++) {
                long pts = r.nextInt(50) == 0 ? r.nextLong() / 4 : i * 16_667L + r.nextInt(80_000);
                e.queued(pts, r.nextInt(50_000) - 10);
                if (r.nextInt(3) == 0) e.shown(pts - r.nextInt(500_000), 16_667, 0);
                if (r.nextInt(900) == 0) e.jumped(pts);
                e.step(16_667, r.nextInt(900_000), r.nextInt(600_000), HOLD);
            }
        } catch (Throwable x) { threw = true; x.printStackTrace(); }
        ok(!threw, "200,000 random frames: no exception");
        System.out.println(fail == 0 ? "ALL PASS" : fail + " FAILED");
        System.exit(fail == 0 ? 0 : 1);
    }

    static void replay(String file) throws Exception {
        Pattern sz = Pattern.compile("SZ pts=(\\d+)\\.\\.(\\d+) n=(\\d+) .*? sz=(\\S+)");
        TreeMap<Long, Integer> frames = new TreeMap<>();
        try (BufferedReader in = new BufferedReader(new FileReader(file))) {
            for (String l; (l = in.readLine()) != null; ) {
                Matcher m = sz.matcher(l);
                if (!m.find()) continue;
                String[] s = m.group(4).split(",");
                if (s.length != Integer.parseInt(m.group(3))) continue;
                long from = Long.parseLong(m.group(1)), to = Long.parseLong(m.group(2));
                // The line gives only the first and last time. A line that spans a rate
                // change has both spacings, so place its frames at 60 fps from the end
                // that fits and at 30 fps for the rest.
                long[] at = times(from, to, s.length, frames.isEmpty() || from - frames.lastKey() > 25_000);
                for (int i = 0; i < s.length; i++) frames.put(at[i], Integer.parseInt(s[i].replace("K", "")));
            }
        }
        Player p = new Player();
        List<Map.Entry<Long, Integer>> all = new ArrayList<>(frames.entrySet());
        long back = 0;
        for (int i = 0, fed = 0; i < all.size(); i++) {
            for (; fed < all.size() && fed <= i + 12; fed++) p.end.queued(all.get(fed).getKey(), all.get(fed).getValue());
            long pts = all.get(i).getKey();
            boolean was = p.inBreak;
            LiveBreakEnd.Step s = p.out(pts);
            if (!was && p.inBreak) System.out.printf("pts=%.3f break on%n", pts / 1e6);
            if (s == LiveBreakEnd.Step.FULL_RATE_BACK) back = pts - p.fast;
            if (s == LiveBreakEnd.Step.SLOW_AGAIN) System.out.printf("pts=%.3f 30 fps again%n", pts / 1e6);
            if (s == LiveBreakEnd.Step.LIFT) System.out.printf("pts=%.3f lift, %.1f s after 60 fps came back (%s)%n", pts / 1e6, (pts - back) / 1e6, p.end.summary());
        }
    }

    static long[] times(long from, long to, int n, boolean slowFirst) {
        long[] at = new long[n];
        int slow = (int) Math.round((to - from - (n - 1) * 16_667.0) / 16_667.0);   // steps of two
        slow = Math.max(0, Math.min(n - 1, slow));
        at[0] = from;
        for (int i = 1; i < n; i++) {
            boolean isSlow = slowFirst ? i <= slow : i > n - 1 - slow;
            at[i] = at[i - 1] + (isSlow ? 33_333 : 16_667);
        }
        return at;
    }
}
