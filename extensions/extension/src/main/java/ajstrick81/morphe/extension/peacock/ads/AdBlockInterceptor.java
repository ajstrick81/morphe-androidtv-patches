package ajstrick81.morphe.extension.peacock.ads;

import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.util.Random;

/**
 * Peacock ATV — OkHttp ad CDN interceptor (Layer 6).
 *
 * Intercepts known ad CDN hostnames and analytics endpoints at the OkHttp
 * layer before any connection is made. Mirrors the Layer 7 WebView strategy
 * with randomized responses to avoid a detectable uniform blocking pattern
 * in FreeWheel's fraud detection system.
 *
 * Response strategy (matches PeacockWebViewHelper):
 *   - Ad CDN hosts:   75% 503, 25% 204
 *   - Analytics hosts: 50% 204, 50% 200
 * No artificial delay is added — see randomAdResponse() below for why.
 *
 * Why 503 for ad CDN (not 200):
 *   503 triggers ExoPlayer's error/skip logic rather than the media parser.
 *   A 200 with a 0-byte body causes UnrecognizedInputFormatException.
 *   204 is safe for non-video endpoints (analytics beacons).
 *
 * Safe CDNs — never intercepted:
 *   *-prd-mc.cdn.peacocktv.com  (slate/fallback content)
 *   *-prd-ns.prd.pck.netskrt.net (content delivery)
 *   *-prd-fy.cdn.peacocktv.com  (confirmed via AGH DNS testing to break
 *                                 sports highlights and game replays — see
 *                                 "USE With Caution" section of the AdGuard
 *                                 user rules; the DNS-layer rule for this
 *                                 shard is disabled for the same reason, so
 *                                 it must not be blocked here either)
 *
 * PCAP confirmed: ad segment traffic is primarily Chromium/WebView (Layer 7).
 * This interceptor catches OkHttp-reachable ad traffic — manifest fetches,
 * analytics beacons, and any CDN connections that leak through the connection
 * pool during extended sessions.
 */
@SuppressWarnings("unused")
public class AdBlockInterceptor implements Interceptor {

    private static final Random RANDOM = new Random();

    // Ad CDN shards confirmed via PCAP/AGH log analysis.
    // Suffix matching covers future group IDs (g007, g008, etc.) automatically.
    //
    // "prd-fy" is intentionally NOT included here — AGH DNS testing confirmed
    // blocking that shard breaks sports highlights and game replay playback.
    // See the AdGuard user rules' "USE With Caution" section, where the
    // equivalent DNS rule was disabled for the same reason.
    //
    // All six shard letters from the AdGuard DNS regex
    // (prd-(cf|cc|ak|ph|dc|at)) must be mirrored here — v2.7 only had
    // ak/cf, leaving cc/ph/dc/at unblocked at the OkHttp layer.
    private static final String[] AD_CDN_SUFFIXES = {
        // TEST BUILD (#404): prd-ak and prd-cf are NOT blocked here. On 7.11.200 both
        // serve real content (trailer and movie manifests), and this build checks
        // whether ads come from them too. See the CDN log lines below.
        "prd-cc.cdn.peacocktv.com",
        "prd-ph.cdn.peacocktv.com",
        "prd-dc.cdn.peacocktv.com",
        "prd-at.cdn.peacocktv.com",
    };

    // Netskrt CDN — block all shards except -ns (content delivery), mirrors
    // PeacockWebViewHelper's NETSKRT_DOMAIN/NETSKRT_SAFE_SUFFIX logic. Catches
    // ad segments fetched directly by ExoPlayer/OkHttp rather than WebView.
    private static final String NETSKRT_DOMAIN = ".prd.pck.netskrt.net";
    private static final String NETSKRT_SAFE_SUFFIX = "-ns.prd.pck.netskrt.net";

    // Ad creative delivery — serves the actual ad video/image asset, not just
    // a beacon. Treated like AD_CDN_SUFFIXES (503/204 skip response) rather
    // than ANALYTICS_DOMAINS (200/204 accepted-beacon response).
    private static final String[] AD_CREATIVE_DOMAINS = {
        "2mdn.net",
    };

    // Analytics and ad decision endpoints reachable via OkHttp.
    //
    // sas.peacocktv.com (Streaming Ad Service) / vac.peacocktv.com (Video Ad
    // Config) are matched here as flat substrings — the proven form shipped
    // through the 1.4.x line. A structural leftmost-label matcher was tried in
    // v1.5.3 to also catch regional shards (sas.f / sas.a) but was reverted
    // after it regressed core screen loading on v7.5.100 (issue #29).
    private static final String[] ANALYTICS_DOMAINS = {
        "fwmrm.net",
        "video-ads-module.ad-tech.nbcuni.com",
        "mediatailor.",
        "sas.peacocktv.com",
        "vac.peacocktv.com",
        "scorecardresearch.com",
        "conviva.com",
        "imrworldwide.com",
        "omtrdc.net",
        "newrelic.com",
        "doubleverify.com",
        "adsafeprotected.com",
        "innovid.com",
        "agkn.com",
        "placed.com",
        "doubleclick.net",
        "rlcdn.com",
        "nbcuas.com",
        "mparticle.com",
        // Added after AGH log analysis — confirmed contacted but previously
        // unblocked at the OkHttp layer:
        "flashtalking.com",
        "researchnow.com",
        "firebaselogging.googleapis.com", // full host only — must not catch play*.googleapis.com
    };

    // sas.peacocktv.com also serves the sign-in device-code flow under
    // /commerce/ and /companion-service/ — never block those (issue #230).
    // Mirrors PeacockWebViewHelper.SAS_SIGNIN_PATHS.
    private static final String SAS_HOST = "sas.peacocktv.com";
    private static final String[] SAS_SIGNIN_PATH_PREFIXES = {
        "/commerce/",
        "/companion-service/",
    };

    @Override
    public Response intercept(Chain chain) throws IOException {
        final String host = chain.request().url().host();

        if (host.contains(SAS_HOST)) {
            final String path = chain.request().url().encodedPath();
            for (final String prefix : SAS_SIGNIN_PATH_PREFIXES) {
                if (path.startsWith(prefix)) {
                    return chain.proceed(chain.request());
                }
            }
        }

        for (final String suffix : AD_CDN_SUFFIXES) {
            if (host.endsWith(suffix)) {
                logCdn(host, chain.request().url().encodedPath(), "BLOCKED");
                return randomAdResponse(chain);
            }
        }

        if (host.endsWith(NETSKRT_DOMAIN) && !host.endsWith(NETSKRT_SAFE_SUFFIX)) {
            return randomAdResponse(chain);
        }

        for (final String domain : AD_CREATIVE_DOMAINS) {
            if (host.contains(domain)) {
                return randomAdResponse(chain);
            }
        }

        for (final String domain : ANALYTICS_DOMAINS) {
            if (host.contains(domain)) {
                return randomAnalyticsResponse(chain);
            }
        }

        final Response response = chain.proceed(chain.request());
        if (host.endsWith(".cdn.peacocktv.com") || host.endsWith(NETSKRT_DOMAIN)) {
            logCdn(host, chain.request().url().encodedPath(), String.valueOf(response.code()));
        }
        return response;
    }

    // ── TEST BUILD (#404): which CDN served what ─────────────────────────────
    // adb logcat -s MORPHE-PCK-CDN. Local log only. Every manifest, the first
    // few requests per host, then one count a minute per host. No query strings,
    // and long path parts (which can hold tokens) are replaced by their length.
    private static final String CDN_TAG = "MORPHE-PCK-CDN";
    private static final int FIRST_PER_HOST = 5;
    private static final long COUNT_EVERY_MS = 60_000L;
    private static final java.util.HashMap<String, long[]> CDN_SEEN = new java.util.HashMap<>(); // {count, last count log}
    private static boolean cdnBanner = false;

    private static void logCdn(final String host, final String path, final String result) {
        try {
            synchronized (CDN_SEEN) {
                final long now = android.os.SystemClock.uptimeMillis();
                if (!cdnBanner) {
                    cdnBanner = true;
                    android.util.Log.i(CDN_TAG, "TEST build (#404): prd-ak and prd-cf not blocked");
                }
                long[] seen = CDN_SEEN.get(host);
                if (seen == null) { seen = new long[] { 0, now }; CDN_SEEN.put(host, seen); }
                seen[0]++;
                final boolean manifest = path.endsWith(".mpd") || path.endsWith(".m3u8");
                if (manifest || seen[0] <= FIRST_PER_HOST) {
                    android.util.Log.i(CDN_TAG, (manifest ? "MANIFEST " : "request ") + result + " " + host + shortPath(path));
                } else if (now - seen[1] >= COUNT_EVERY_MS) {
                    seen[1] = now;
                    android.util.Log.i(CDN_TAG, "count " + host + " total=" + seen[0] + " last=" + result + " " + shortPath(path));
                }
            }
        } catch (final Throwable ignored) {
            // Logging must never affect playback.
        }
    }

    private static String shortPath(final String path) {
        final StringBuilder b = new StringBuilder();
        for (final String part : path.split("/")) {
            if (part.isEmpty()) continue;
            b.append('/').append(part.length() > 40 ? "<" + part.length() + ">" : part);
        }
        return b.length() > 240 ? b.substring(0, 240) + "..." : b.toString();
    }

    /**
     * Randomized response for ad video CDN requests.
     * Uses 503 as primary to trigger ExoPlayer's error/skip path.
     * Mixes in 204 to avoid a uniform blocking pattern.
     *
     * No artificial delay here (unlike the status-code mix, which is the
     * actual anti-fraud-detection signal): NetworkingKt.getOkHttpClient()
     * builds a brand-new OkHttpClient — with its own Dispatcher thread pool —
     * on every call, confirmed via decompilation. Stock app tolerates this
     * because requests on those ephemeral clients finish fast and the threads
     * get reaped quickly. A Thread.sleep() here held those ephemeral worker
     * threads open longer, and on a memory-constrained Android TV box the
     * ephemeral clients piled up faster than they could be reaped, causing a
     * sustained Java-heap GC pressure climb to OOM within ~2.5 minutes of
     * launch (issue #29 follow-up) — never observed in the unpatched app.
     */
    private static Response randomAdResponse(final Chain chain) {
        int roll = RANDOM.nextInt(100);
        int code = (roll < 25) ? 204 : 503;
        String message = (code == 204) ? "No Content" : "Service Unavailable";

        return new Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .body(ResponseBody.create(
                MediaType.parse("text/plain; charset=utf-8"), ""))
            .build();
    }

    /**
     * Randomized response for analytics/beacon endpoints.
     * Uses 204 as primary — normal server behaviour for accepted beacons.
     * Looks like server-side suppression rather than client-side blocking.
     *
     * No artificial delay — see randomAdResponse() above.
     */
    private static Response randomAnalyticsResponse(final Chain chain) {
        int roll = RANDOM.nextInt(100);
        int code = (roll < 50) ? 204 : 200;
        String message = (code == 204) ? "No Content" : "OK";

        return new Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .body(ResponseBody.create(
                MediaType.parse("text/plain; charset=utf-8"), ""))
            .build();
    }
}
