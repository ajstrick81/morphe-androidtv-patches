package ajstrick81.morphe.extension.xbox.debug;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Xbox for Fire TV: opt-in, on-device log of how the pre-game ads are delivered.
 *
 * A trace opens when the page goes to /launch/ (or a large video starts) and closes once the
 * game stream has run for a few seconds, or the page has gone quiet. It records:
 *   request  each new kind of request, with host and path shape
 *   page     changes in the page's video players, large iframes, ad label and linked sites
 *   summary  requests per host, for the whole trace
 *
 * Output: logcat tag XboxAdTrace, and xbox_ad_trace.txt in the app's external files folder.
 * Nothing is uploaded, and requests are only read, never blocked or changed.
 *
 * Redaction: query values are dropped (names stay), path parts that look like IDs become
 * &lt;id&gt;, and Microsoft's own hosts are logged without any path. Those carry account and
 * session details, and they are not part of the question this answers.
 */
@SuppressWarnings("unused")
public final class XboxAdTrace {
    private static final String TAG = "XboxAdTrace";
    private static final String FILE_NAME = "xbox_ad_trace.txt";
    private static final long MAX_FILE_BYTES = 1024 * 1024;

    private static final long POLL_TRACE_MS = 500;
    private static final long POLL_IDLE_MS = 1000;
    private static final long REPLY_TIMEOUT_MS = 5000;
    /** Requests kept from before a trace opens: the ad decision may be fetched early. */
    private static final int BACKLOG = 200;
    private static final long BACKLOG_MS = 15000;
    private static final long GAME_TAIL_MS = 5000;
    private static final long QUIET_MS = 15000;

    /** Logged by host name only. */
    private static final String[] MICROSOFT = {
        "xbox.com", "xboxlive.com", "xboxservices.com", "gamepass.com", "microsoft.com",
        "live.com", "microsoftonline.com", "msauth.net", "msftauth.net", "windows.net",
        "azure.com", "azureedge.net", "playfabapi.com",
    };

    private static final class Request {
        final long at;
        final String method;
        final Uri url;

        Request(long at, String method, Uri url) {
            this.at = at;
            this.method = method;
            this.url = url;
        }
    }

    // Everything below WORKER is only touched on that one thread.
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "xbox-ad-trace");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final ArrayDeque<Request> backlog = new ArrayDeque<>();
    private static final Map<String, Integer> shapes = new LinkedHashMap<>();
    private static final Map<String, Integer> hosts = new LinkedHashMap<>();
    private static File file;
    private static long openedAt;   // 0 = no trace open
    private static long gameSince;
    private static long quietSince;
    private static String lastPage = "";

    private static Poller current;  // main thread only

    private XboxAdTrace() {
    }

    /** Called from injected smali on every page load, on the main thread. Never throws. */
    public static void attach(WebView view) {
        try {
            if (view == null) return;
            if (current != null) {
                if (current.webView.get() == view) return;
                current.stopped = true;
            }
            File dir = view.getContext().getExternalFilesDir(null);
            File target = dir == null ? null : new File(dir, FILE_NAME);
            work(() -> file = target);
            current = new Poller(view);
            current.handler.post(current);
            Log.i(TAG, "logger on, writing to " + target);
        } catch (Throwable t) {
            Log.e(TAG, "attach failed; nothing will be logged", t);
        }
    }

    /** Called from injected smali for every request, on WebView network threads. */
    public static void onRequest(WebResourceRequest request) {
        try {
            if (request == null) return;
            Uri url = request.getUrl();
            if (url == null || url.getHost() == null) return;
            String scheme = url.getScheme();
            if (!"https".equals(scheme) && !"http".equals(scheme)) return;
            Request r = new Request(SystemClock.elapsedRealtime(), request.getMethod(), url);
            work(() -> record(r));
        } catch (Throwable t) {
            Log.e(TAG, "request not logged", t);
        }
    }

    private static void work(Runnable job) {
        WORKER.execute(() -> {
            try {
                job.run();
            } catch (Throwable t) {
                Log.e(TAG, "log entry failed", t);
            }
        });
    }

    // ── Worker thread ────────────────────────────────────────────────────────

    private static void record(Request r) {
        if (openedAt == 0) {
            backlog.addLast(r);
            if (backlog.size() > BACKLOG) backlog.removeFirst();
            return;
        }
        String host = r.url.getHost().toLowerCase(Locale.ROOT);
        count(hosts, host);
        String shape = r.method + " " + host + (isMicrosoft(host) ? "" : shapeOf(r.url));
        if (count(shapes, shape) == 1) write(r.at, "request " + shape);
    }

    private static int count(Map<String, Integer> map, String key) {
        Integer n = map.get(key);
        int next = n == null ? 1 : n + 1;
        map.put(key, next);
        return next;
    }

    private static void onPage(long now, JSONObject page) {
        boolean game = page.optBoolean("game");
        boolean active = !game && (page.optBoolean("launch") || page.optBoolean("big"));

        if (openedAt == 0) {
            if (!active) return;
            open(now);
        }
        String text = describe(page);
        if (!text.equals(lastPage)) {
            lastPage = text;
            write(now, "page " + text);
        }
        gameSince = !game ? 0 : gameSince == 0 ? now : gameSince;
        quietSince = active || game ? 0 : quietSince == 0 ? now : quietSince;
        if (gameSince != 0 && now - gameSince > GAME_TAIL_MS) {
            close(now, "game stream running");
        } else if (quietSince != 0 && now - quietSince > QUIET_MS) {
            close(now, "left the launch page");
        }
    }

    private static void open(long now) {
        openedAt = now;
        if (file != null && file.length() > MAX_FILE_BYTES && !file.delete()) file = null;
        write(now, "=== trace start ===");
        for (Request r : backlog) {
            if (now - r.at <= BACKLOG_MS) record(r);
        }
        backlog.clear();
    }

    private static void close(long now, String reason) {
        for (Map.Entry<String, Integer> e : hosts.entrySet()) {
            write(now, "summary " + e.getValue() + "x " + e.getKey());
        }
        write(now, "=== trace end: " + reason + " ===");
        openedAt = gameSince = quietSince = 0;
        lastPage = "";
        hosts.clear();
        shapes.clear();
    }

    private static void write(long at, String text) {
        String line = String.format(Locale.ROOT, "%+.2fs %s", (at - openedAt) / 1000.0, text);
        Log.i(TAG, line);
        if (file == null) return;
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write((line + "\n").getBytes("UTF-8"));
        } catch (Exception e) {
            Log.e(TAG, "file logging off: " + e.getMessage(), null);
            file = null;
        }
    }

    // ── Formatting and redaction ─────────────────────────────────────────────

    static boolean isMicrosoft(String host) {
        for (String suffix : MICROSOFT) {
            if (host.equals(suffix) || host.endsWith("." + suffix)) return true;
        }
        return false;
    }

    /** "/v1/abc123def456/spot.mp4?user=joe" becomes "/v1/&lt;id&gt;/spot.mp4?user". */
    static String shapeOf(Uri url) {
        StringBuilder s = new StringBuilder();
        String path = url.getPath();
        if (path != null) {
            int parts = 0;
            for (String part : path.split("/")) {
                if (part.isEmpty()) continue;
                if (++parts > 8) {
                    s.append("/...");
                    break;
                }
                s.append('/').append(redact(part));
            }
        }
        String query = url.getEncodedQuery();
        if (query != null && !query.isEmpty()) {
            char separator = '?';
            int names = 0;
            for (String pair : query.split("[&;]")) {
                if (++names > 15) break;
                int eq = pair.indexOf('=');
                // No "=" means the whole thing is a value, not a name.
                s.append(separator).append(eq < 0 ? "<value>" : redact(pair.substring(0, eq)));
                separator = '&';
            }
        }
        return s.toString();
    }

    static String redact(String part) {
        int dot = part.lastIndexOf('.');
        String extension = dot > 0 && part.substring(dot).matches("\\.[A-Za-z][A-Za-z0-9]{1,4}")
                ? part.substring(dot) : "";
        String name = part.substring(0, part.length() - extension.length());
        boolean plain = name.matches("[A-Za-z0-9_.-]{1,24}")
                && !name.matches("\\d{4,}")
                && !(name.length() >= 8 && name.matches(".*\\d.*"));
        return (plain ? name : "<id>") + extension;
    }

    private static String describe(JSONObject page) {
        StringBuilder s = new StringBuilder("path=").append(page.optString("path"));
        if (page.optBoolean("game")) s.append(" GAME-STREAM");
        if (page.optBoolean("sw")) s.append(" service-worker");
        String label = page.optString("label");
        if (!label.isEmpty()) s.append(" label=\"").append(label).append('"');
        append(s, " video[", page.optJSONArray("videos"));
        append(s, " iframe[", page.optJSONArray("frames"));
        append(s, " links-to[", page.optJSONArray("links"));
        return s.toString();
    }

    private static void append(StringBuilder s, String open, JSONArray items) {
        if (items == null) return;
        for (int i = 0; i < items.length(); i++) {
            s.append(open).append(items.optString(i)).append(']');
        }
    }

    // ── Main thread ──────────────────────────────────────────────────────────

    private static final class Poller implements Runnable, ValueCallback<String> {
        final WeakReference<WebView> webView;
        final Handler handler = new Handler(Looper.getMainLooper());
        boolean stopped;
        private long delay = POLL_IDLE_MS;
        private long askedAt;

        Poller(WebView view) {
            webView = new WeakReference<>(view);
        }

        @Override
        public void run() {
            WebView view = webView.get();
            if (stopped || view == null) return;
            try {
                long now = SystemClock.elapsedRealtime();
                boolean waiting = askedAt != 0 && now - askedAt < REPLY_TIMEOUT_MS;
                if (!waiting && isXboxPage(view.getUrl())) {
                    askedAt = now;
                    view.evaluateJavascript(SNAPSHOT, this);
                }
            } catch (Throwable t) {
                Log.e(TAG, "poll failed", t);
            }
            handler.postDelayed(this, delay);
        }

        @Override
        public void onReceiveValue(String json) {
            askedAt = 0;
            try {
                if (json == null || !json.startsWith("{")) return;
                JSONObject page = new JSONObject(json);
                delay = page.optBoolean("launch") || page.optBoolean("big")
                        ? POLL_TRACE_MS : POLL_IDLE_MS;
                long now = SystemClock.elapsedRealtime();
                work(() -> onPage(now, page));
            } catch (Throwable t) {
                Log.e(TAG, "bad reply from the page", t);
            }
        }

        private static boolean isXboxPage(String url) {
            if (url == null) return false;
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            return "https".equals(uri.getScheme())
                    && ("play.xbox.com".equals(host) || "www.xbox.com".equals(host));
        }
    }

    /**
     * Read-only page snapshot. Each video is one string:
     *   kind (stream = WebRTC game, mse = streamed through a script, file = plain URL),
     *   host, length, size on screen, state, and IMA's title if present.
     * Large iframes on another site are listed because the slate cannot see inside them.
     * Linked sites are only collected while a large video plays, to show who is advertising.
     */
    static final String SNAPSHOT = ""
        + "(function(){"
        + "var W=innerWidth,H=innerHeight,path=location.pathname;"
        + "var out={path:'/'+(path.split('/')[1]||''),launch:/(^|\\/)launch(\\/|$)/.test(path),"
        +   "game:false,big:false,videos:[],frames:[],links:[],label:'',"
        +   "sw:!!(navigator.serviceWorker&&navigator.serviceWorker.controller)};"
        + "function hostOf(u){try{return new URL(u,location.href).hostname}catch(e){return ''}}"
        + "function share(r){var w=Math.min(r.right,W)-Math.max(r.left,0),"
        +   "h=Math.min(r.bottom,H)-Math.max(r.top,0);return w>0&&h>0?w*h/(W*H):0}"
        + "function scan(doc,where,depth){"
        +   "doc.querySelectorAll('video').forEach(function(v){"
        +     "var stream=Object.prototype.toString.call(v.srcObject)==='[object MediaStream]';"
        +     "var on=!v.paused&&!v.ended&&v.readyState>=2,p=share(v.getBoundingClientRect());"
        +     "if(stream&&on&&v.videoWidth>0)out.game=true;"
        +     "if(!stream&&on&&p>=0.5&&!v.loop)out.big=true;"
        +     "var kind=stream?'stream':/^blob:/.test(v.currentSrc)?'mse':v.currentSrc?'file':'empty';"
        +     "var d=isFinite(v.duration)?Math.round(v.duration)+'s':'?';"
        +     "out.videos.push([kind,kind==='file'?hostOf(v.currentSrc):'-',d,"
        +       "Math.round(p*100)+'%',on?'playing':v.ended?'ended':'idle',"
        +       "v.muted?'muted':'sound'].concat(v.title?['title='+v.title.slice(0,30)]:[])"
        +       ".concat(where?['in iframe']:[]).join(' '))});"
        +   "doc.querySelectorAll('iframe').forEach(function(f){"
        +     "var inner=null;try{inner=f.contentDocument}catch(e){}"
        +     "if(inner){if(depth<2)scan(inner,true,depth+1)}"
        +     "else if(share(f.getBoundingClientRect())>0.05)"
        +       "out.frames.push(hostOf(f.src)+' '"
        +         "+Math.round(share(f.getBoundingClientRect())*100)+'%')})}"
        + "scan(document,false,0);"
        + "if(out.big||out.launch){"
        +   "var m=/\\bad\\s*\\d+\\s*(of|\\/)\\s*\\d+|\\badvertisement\\b/i"
        +     ".exec((document.body.innerText||'').slice(0,4000));"
        +   "if(m)out.label=m[0]}"
        + "if(out.big){var seen={};document.querySelectorAll('a[href^=\"http\"]').forEach("
        +   "function(a){var h=hostOf(a.href);if(h&&h!==location.hostname&&!seen[h]"
        +     "&&out.links.length<10){seen[h]=1;out.links.push(h)}})}"
        + "return out})()";
}
