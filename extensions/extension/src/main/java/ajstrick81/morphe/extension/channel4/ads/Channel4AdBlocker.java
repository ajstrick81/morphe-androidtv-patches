package ajstrick81.morphe.extension.channel4.ads;

import android.net.Uri;
import android.util.Log;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Channel 4 Android TV: answers the web player's ad requests with "no ads".
 *
 * The app is a WebView around Channel 4's remote web app, which makes one FreeWheel ad
 * request per programme and takes its pre-rolls, mid-rolls and pause ads from the answer.
 * It asks Channel 4's ad proxy first and, if that fails, FreeWheel directly, so both have
 * to be answered. Called from the shouldInterceptRequest override that the patch adds to
 * the app's WebViewClient; null lets a request load normally.
 *
 * Why the reply is a 200 with "{}" as text/plain, and not a 204 or a failure:
 *  - The app reads the proxy's answer as an object but runs JSON.parse on the text of
 *    FreeWheel's. "{}" as text/plain gives a clean "no ad slots" on both. A 204, or "{}"
 *    as application/json, makes the direct one throw (web app 26.2.0).
 *  - A failed proxy request makes the app retry with FreeWheel.
 *  - Until its first page has loaded, the app shows "Connection Error" when any request
 *    fails, so ad requests must never fail.
 *
 * Not touched: Channel 4's own hosts (programmes, sign-in, playback, DRM), live streams,
 * and analytics.
 */
@SuppressWarnings("unused")
public final class Channel4AdBlocker {
    private static final String TAG = "MORPHE-C4";

    private static final String FREEWHEEL = "fwmrm.net";

    /** What an ad request always names: FreeWheel network, site section and programme. */
    private static final String[] AD_REQUEST_PARAMS = {"nw", "csid", "caid"};

    private static final byte[] NO_ADS = "{}".getBytes(StandardCharsets.US_ASCII);

    /** A transparent 1x1 GIF, for sponsor badges and tracking pixels. */
    private static final byte[] BLANK_IMAGE = {
        'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, (byte) 0x80, 0, 0, 0, 0, 0,
        (byte) 0xFF, (byte) 0xFF, (byte) 0xFF, 0x21, (byte) 0xF9, 4, 1, 0, 0, 0, 0,
        0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 0x44, 1, 0, 0x3B,
    };

    private static volatile boolean announced;

    private Channel4AdBlocker() {
    }

    /**
     * @return a "no ads" reply for an ad request, otherwise null (load it normally).
     *         Never throws: it runs on a WebView background thread.
     */
    public static WebResourceResponse intercept(WebResourceRequest request) {
        try {
            if (request == null) return null;
            if (!announced) {
                announced = true;
                Log.i(TAG, "active: watching the web player's requests");
            }
            if (request.isForMainFrame()) return null;
            Uri url = request.getUrl();
            if (url == null) return null;
            if (!isAdRequest(url)) {
                // Off by default. If ads come back, this shows which host served them:
                // adb shell setprop log.tag.MORPHE-C4 DEBUG
                if (Log.isLoggable(TAG, Log.DEBUG)) {
                    Log.d(TAG, "passed: " + url.getHost() + url.getPath());
                }
                return null;
            }

            Map<String, String> headers = corsHeaders(request);
            if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
                return reply("text/plain", "utf-8", 204, "No Content", headers, new byte[0]);
            }

            boolean video = isVideoAdRequest(url);
            // Host and path only: the query carries the viewer's account id.
            Log.i(TAG, "no-ads reply (" + (video ? "video" : "image") + "): "
                    + url.getHost() + url.getPath());
            return video
                    ? reply("text/plain", "utf-8", 200, "OK", headers, NO_ADS)
                    : reply("image/gif", null, 200, "OK", headers, BLANK_IMAGE);
        } catch (Throwable t) {
            Log.e(TAG, "intercept failed; letting the request through", t);
            return null;
        }
    }

    /**
     * Anything on FreeWheel's domain, or a FreeWheel video ad request sent to another host.
     * The second case is Channel 4's ad proxy: its host is only known at run time, but the
     * app always builds the same FreeWheel query for it. Live streams carry some FreeWheel
     * parameters too, but never this set with resp=json.
     */
    static boolean isAdRequest(Uri url) {
        String host = url.getHost();
        if (host == null) return false;
        host = host.toLowerCase(Locale.ROOT);
        if (host.equals(FREEWHEEL) || host.endsWith("." + FREEWHEEL)) return true;

        if (!isVideoAdRequest(url)) return false;
        for (String param : AD_REQUEST_PARAMS) {
            if (url.getQueryParameter(param) == null) return false;
        }
        return true;
    }

    private static boolean isVideoAdRequest(Uri url) {
        return "json".equals(url.getQueryParameter("resp"));
    }

    /**
     * The web player may only read a reply from another host if the reply says so. The proxy
     * request also has custom headers, so WebView may send an OPTIONS request first to ask
     * whether they are allowed; allow what it asks for.
     */
    private static Map<String, String> corsHeaders(WebResourceRequest request) {
        Map<String, String> headers = new HashMap<>();
        String origin = header(request, "Origin");
        headers.put("Access-Control-Allow-Origin", origin != null ? origin : "*");
        if (origin != null) headers.put("Access-Control-Allow-Credentials", "true");
        String wanted = header(request, "Access-Control-Request-Headers");
        headers.put("Access-Control-Allow-Methods", "GET, OPTIONS");
        // "*" does not cover Authorization, so name it.
        headers.put("Access-Control-Allow-Headers", wanted != null ? wanted : "Authorization, *");
        headers.put("Cache-Control", "no-store");
        return headers;
    }

    private static WebResourceResponse reply(String type, String encoding, int status,
            String reason, Map<String, String> headers, byte[] body) {
        return new WebResourceResponse(type, encoding, status, reason, headers,
                new ByteArrayInputStream(body));
    }

    private static String header(WebResourceRequest request, String name) {
        Map<String, String> headers = request.getRequestHeaders();
        if (headers == null) return null;
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (name.equalsIgnoreCase(entry.getKey())) return entry.getValue();
        }
        return null;
    }
}
