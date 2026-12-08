package ajstrick81.morphe.extension.pluto.ads;

import android.util.Log;

import androidx.media3.exoplayer.dash.manifest.AdaptationSet;
import androidx.media3.exoplayer.dash.manifest.BaseUrl;
import androidx.media3.exoplayer.dash.manifest.DashManifest;
import androidx.media3.exoplayer.dash.manifest.Period;
import androidx.media3.exoplayer.dash.manifest.Representation;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Host test for the Pluto 5.66 VOD strip (PlutoDashManifestProbe.stripAdPeriods).
 * Run with testing/pluto/run_strip_test.sh. The media3 classes are host stand-ins
 * (testing/pluto/stubs); CI also compiles the real code against media3 in the
 * Gradle build.
 *
 * URL shapes follow the ones recorded in the repo: content clips
 * ".../clip/<id>_<Title>/..." (#144), ad spots "_ad%2Fcreative" (#144),
 * "_ad_bumper_animation" (#144), click-tracked "/mp4/v1/.../video_NNN.mp4" with
 * "id3(p=clik" (#251), channel bumpers "..._kids_bumper_..." and reordered
 * creatives "p(prd/creative/59_ad/<id>_ad/...)" (#298). Test 8 replays a real 5.66
 * manifest logged on a device (testing/pluto/fixtures/scrooged-371.txt, #371).
 */
public final class TestPlutoStrip {

    private static int passed = 0, failed = 0;

    private static void check(boolean ok, String what) {
        if (ok) {
            passed++;
            System.out.println("  ok   " + what);
        } else {
            failed++;
            System.out.println("  FAIL " + what);
        }
    }

    private static final String TITLE = "5f1a2b3c4d5e6f7a8b9c0d1e";   // 24-hex asset id
    private static final String AD1 = "60aa11bb22cc33dd44ee55ff";
    private static final String AD2 = "61bb22cc33dd44ee55ff6600";
    private static final String CLIK = "62cc33dd44ee55ff66007711";
    private static final String BUMP = "63dd44ee55ff660077118822";
    private static final String CREA = "64ee55ff6600771188229933";
    private static final String ODD = "65ff660077118822993300aa";

    private static String content(String id, String title) {
        return "https://siloh.pluto.tv/abc/627_Studio/clip/" + id + "_" + title + "/720pDRM/main.mpd?jwt=secret";
    }

    private static String adSpot(String id) {
        return "https://service-stitcher.pluto.tv/v1/mp4/x/p(siloh%2F4_ad%2Fcreative%2F" + id + "_ad%2F720p)/seg.mp4";
    }

    /** A period: its id, duration and one BaseUrl. */
    private static final class Spec {
        final String id, url;
        final long durMs;

        Spec(String id, long durMs, String url) {
            this.id = id;
            this.durMs = durMs;
            this.url = url;
        }
    }

    private static long stamp = 1700000000L;

    /** A period whose id has Pluto's "<asset id>-<timestamp>" shape. */
    private static Spec p(String asset, long durMs, String url) {
        return new Spec(asset + "-" + (stamp++), durMs, url);
    }

    private static DashManifest manifest(boolean dynamic, List<Spec> specs) {
        List<Period> periods = new ArrayList<>();
        long start = 0;
        for (Spec s : specs) {
            Representation rep = new Representation(Collections.singletonList(new BaseUrl(s.url)));
            AdaptationSet set = new AdaptationSet(Collections.singletonList(rep));
            periods.add(new Period(s.id, start, Collections.singletonList(set), Collections.emptyList(), null));
            start += s.durMs;
        }
        return new DashManifest(0, start, 2000, dynamic, 0, 0, 0, 0, null, null, null, null, periods);
    }

    private static long sumKept(DashManifest m) {
        long t = 0;
        for (int i = 0; i < m.getPeriodCount(); i++) t += m.getPeriodDurationMs(i);
        return t;
    }

    private static boolean contiguous(DashManifest m) {
        long cursor = 0;
        for (int i = 0; i < m.getPeriodCount(); i++) {
            if (m.getPeriod(i).startMs != cursor) return false;
            cursor += m.getPeriodDurationMs(i);
        }
        return cursor == m.durationMs;
    }

    private static boolean logged(String needle) {
        for (String l : Log.lines) if (l.contains(needle)) return true;
        return false;
    }

    private static List<String> keptIds(DashManifest m) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < m.getPeriodCount(); i++) ids.add(m.getPeriod(i).id);
        return ids;
    }

    private static final Pattern PERIOD = Pattern.compile("^period (\\d+) id=(\\S+) start=(\\d+)ms dur=(\\d+)ms (.+?) url=(.*)$");

    /**
     * Rebuilds a logged manifest from its period lines and compares our log with the device's.
     * The logged URLs are shortened in the middle ("…"), so a marker the device matched can be
     * hidden from the host. Such a period must then still be removed by the content-id rule:
     * "AD(token)" on the device may read "AD(not title)" here, but only for a shortened URL, and
     * the STRIPPED line's "by content id" count rises by the same number. Everything else (each
     * keep or remove decision, the ids, starts, durations and totals) has to match exactly.
     */
    private static void replay(Path fixture) {
        String name = fixture.getFileName().toString();
        List<String> lines;
        try {
            lines = Files.readAllLines(fixture, StandardCharsets.UTF_8);
        } catch (Exception e) {
            check(false, name + ": readable (" + e + ")");
            return;
        }
        List<Spec> specs = new ArrayList<>();
        List<String> expected = new ArrayList<>();
        long cursor = 0;
        boolean starts = true;
        for (String l : lines) {
            if (l.isEmpty() || l.startsWith("#")) continue;
            expected.add(l);
            Matcher m = PERIOD.matcher(l);
            if (!m.matches()) continue;
            starts &= Long.parseLong(m.group(3)) == cursor;
            long dur = Long.parseLong(m.group(4));
            cursor += dur;
            specs.add(new Spec(m.group(2), dur, m.group(6)));
        }
        check(starts && !specs.isEmpty(), name + ": " + specs.size() + " periods, logged starts are contiguous");
        Log.lines.clear();
        PlutoDashManifestProbe.stripAdPeriods(manifest(false, specs));
        List<String> got = new ArrayList<>();
        for (String l : Log.lines) {
            String msg = l.substring(l.indexOf(": ") + 2);
            if (msg.startsWith("period ") || msg.startsWith("ad rule:") || msg.startsWith("STRIPPED")) got.add(msg);
        }
        int hidden = 0;
        String stripped = null, firstDiff = null;
        for (int i = 0; i < Math.max(expected.size(), got.size()); i++) {
            String e = i < expected.size() ? expected.get(i) : "<none>", g = i < got.size() ? got.get(i) : "<none>";
            if (e.startsWith("STRIPPED")) { stripped = e; continue; }
            if (e.equals(g)) continue;
            if (e.contains("\u2026") && e.replace(" AD(token) url=", " AD(not title) url=").equals(g)) { hidden++; continue; }
            if (firstDiff == null) firstDiff = "device: " + e + "\n         host:   " + g;
        }
        check(firstDiff == null, name + ": every period verdict and the rule match the device log"
                + (hidden > 0 ? " (" + hidden + " marker hidden by the shortened URL, removed by content id)" : "")
                + (firstDiff == null ? "" : "\n         " + firstDiff));
        String want = null;
        if (stripped != null) {
            Matcher c = Pattern.compile("\\((\\d+) by content id\\)").matcher(stripped);
            want = c.find() ? stripped.substring(0, c.start(1)) + (Integer.parseInt(c.group(1)) + hidden) + stripped.substring(c.end(1)) : stripped;
        }
        check(want != null && got.contains(want), name + ": totals match the device (" + stripped + ")");
    }

    public static void main(String[] args) {
        System.out.println("Pluto 5.66 VOD strip");

        // 1. Every known ad flavour around a title, plus an ad with no token at all (#371).
        Log.lines.clear();
        List<Spec> movie = new ArrayList<>();
        movie.add(p(TITLE, 1_000_000, content(TITLE, "Star_Trek_Insurrection")));
        movie.add(p(AD1, 30_000, adSpot(AD1)));                                                  // token
        movie.add(p(BUMP, 5_000, "https://x.pluto.tv/p(757_Pluto_TV_OandO/clip/" + BUMP
                + "_ptv_10169_kids_bumper_a)/1080p/seg.mp4"));                                          // _bumper
        movie.add(p(CLIK, 15_000, "https://x.pluto.tv/mp4/v1/id3(p=clik,c=1)/video_123.mp4"));   // id3(p=clik
        movie.add(p(CREA, 30_000, "https://x.pluto.tv/p(prd/creative/59_ad/" + CREA
                + "_ad/720p)/seg.mp4"));                                                                // /creative/
        movie.add(p(AD2, 31_000, "https://cdn.example.net/media/v2/" + AD2 + "/video_777.mp4")); // no token: content id
        movie.add(p(TITLE, 2_000_000, content(TITLE, "Star_Trek_Insurrection")));
        movie.add(p(ODD, 200_000, "https://cdn.example.net/media/v2/" + ODD + "/long.mp4"));     // >180 s, no token: kept
        movie.add(p(TITLE, 1_500_000, "https://siloh.pluto.tv/abc/627_Studio/dash/" + TITLE + "/part3.mpd")); // title id, no /clip/
        DashManifest in = manifest(false, movie);
        DashManifest out = PlutoDashManifestProbe.stripAdPeriods(in);
        check(out != in, "movie: manifest rewritten");
        check(out.getPeriodCount() == 4, "movie: kept 3 title periods + the long non-title one (got " + out.getPeriodCount() + ")");
        check(sumKept(out) == 1_000_000 + 2_000_000 + 200_000 + 1_500_000, "movie: kept duration = title + long period");
        check(contiguous(out), "movie: kept periods re-based contiguous, duration matches");
        check(logged("ad rule: content-id [" + TITLE + "]"), "movie: content-id rule chosen");
        check(logged("STRIPPED 5 ad periods (1 by content id)"), "movie: 4 by token + 1 by content id");
        check(logged("AD(not title)") && logged("keep(long, not title)"), "movie: per-period verdicts logged");
        check(!logged("jwt=secret"), "movie: query strings left out of the log");
        // A bookmark 30 s before the original end overshoots the stripped duration, so it
        // is remapped back by the 111 s of ads removed before it (#147 with #371's drops).
        long origEnd = 4_811_000, keptDur = sumKept(out);
        long mapped = PlutoDashManifestProbe.mapResumePosition(() -> keptDur, origEnd - 30_000);
        check(mapped == origEnd - 30_000 - 111_000, "resume: overshooting bookmark moved back by the removed ads (" + mapped + ")");

        // 2. Ids without the <asset>-<timestamp> shape: tokens only, unknown flavour kept.
        Log.lines.clear();
        List<Spec> plain = new ArrayList<>();
        plain.add(new Spec("0", 1_000_000, content(TITLE, "Scrooged")));
        plain.add(new Spec("1", 30_000, adSpot(AD1)));
        plain.add(new Spec("2", 31_000, "https://cdn.example.net/media/v2/" + AD2 + "/video_777.mp4"));
        plain.add(new Spec("3", 1_000_000, content(TITLE, "Scrooged")));
        out = PlutoDashManifestProbe.stripAdPeriods(manifest(false, plain));
        check(logged("ad rule: tokens"), "plain ids: falls back to tokens");
        check(out.getPeriodCount() == 3 && keptIds(out).contains("2"), "plain ids: token ad removed, unknown period kept");

        // 3. Title ids that cover under half the manifest: tokens only (never guess).
        Log.lines.clear();
        List<Spec> thin = new ArrayList<>();
        thin.add(p(TITLE, 400_000, content(TITLE, "Short")));
        thin.add(p(ODD, 150_000, "https://cdn.example.net/content/" + ODD + "/a.mp4"));
        thin.add(p(AD2, 150_000, "https://cdn.example.net/content/" + AD2 + "/b.mp4"));
        thin.add(p(CLIK, 150_000, "https://cdn.example.net/content/" + CLIK + "/c.mp4"));
        thin.add(p(CREA, 150_000, "https://cdn.example.net/content/" + CREA + "/d.mp4"));
        out = PlutoDashManifestProbe.stripAdPeriods(manifest(false, thin));
        check(logged("content-id rule off"), "thin: rule switched off and logged");
        check(out.getPeriodCount() == 5, "thin: nothing removed without a token");

        // 4. Titles that contain the token words in another case are content.
        Log.lines.clear();
        check(!PlutoDashManifestProbe.hasAdSignature(content(TITLE, "Bumper_Cars")), "token: _Bumper_ in a title is not an ad");
        check(!PlutoDashManifestProbe.hasAdSignature(content(TITLE, "Creative_Minds")), "token: _Creative_ in a title is not an ad");
        check(!PlutoDashManifestProbe.hasAdSignature("https://siloh.pluto.tv/x/clip/" + TITLE + "_Clik_Clak/720p/m.mpd"), "token: clip urls never match id3(p=clik");
        check(PlutoDashManifestProbe.hasAdSignature("https://x/p(prd%2Fcreative%2F59_ad%2Fab_ad)/s.mp4"), "token: encoded /creative/ segment");
        check(PlutoDashManifestProbe.hasAdSignature("https://x/mp4/v1/id3(p%3Dclik,c=1)/video_1.mp4"), "token: encoded id3(p=clik");

        // 5. #144 regression: un-DRM'd content kept, the ad bumper removed.
        Log.lines.clear();
        List<Spec> sweep = new ArrayList<>();
        sweep.add(p(TITLE, 600_000, "https://siloh.pluto.tv/a/627_Fremantle/clip/" + TITLE
                + "_Supermarket_Sweep_Episode_1151/720p/main.mpd"));
        sweep.add(p(BUMP, 10_000, "https://siloh.pluto.tv/a/196_Pluto_TV_OandO/clip/" + BUMP
                + "_ad_bumper_animation/1080pDRM/main.mpd"));
        sweep.add(p(AD1, 30_000, adSpot(AD1)));
        sweep.add(p(TITLE, 700_000, "https://siloh.pluto.tv/a/627_Fremantle/clip/" + TITLE
                + "_Supermarket_Sweep_Episode_1151/720p/main.mpd"));
        out = PlutoDashManifestProbe.stripAdPeriods(manifest(false, sweep));
        check(out.getPeriodCount() == 2 && sumKept(out) == 1_300_000, "#144: un-DRM'd episode kept whole, bumper + spot removed");

        // 6. Live manifests are never touched.
        Log.lines.clear();
        DashManifest live = manifest(true, movie);
        check(PlutoDashManifestProbe.stripAdPeriods(live) == live, "live: dynamic manifest returned untouched");

        // 7. The <40% guard still backstops an over-strip.
        Log.lines.clear();
        List<Spec> mostlyAds = new ArrayList<>();
        mostlyAds.add(p(TITLE, 100_000, content(TITLE, "Promo")));
        for (int i = 0; i < 8; i++) mostlyAds.add(p(AD1, 30_000, adSpot(AD1)));
        DashManifest heavy = manifest(false, mostlyAds);
        check(PlutoDashManifestProbe.stripAdPeriods(heavy) == heavy && logged("GUARD tripped"), "guard: <40% kept -> original manifest");

        // 8. A real 5.66 manifest from a device (#371): every period line and both summary lines
        //    must come out exactly as the device logged them.
        replay(Paths.get(System.getProperty("pluto.fixtures", "testing/pluto/fixtures"), "scrooged-371.txt"));

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
