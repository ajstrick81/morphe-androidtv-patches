package ajstrick81.morphe.extension.xbox.ads;

import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.lang.ref.WeakReference;

/**
 * Xbox for Fire TV: covers and mutes the ad pod shown before a free cloud gaming session.
 *
 * The app is a Cordova WebView on play.xbox.com, so nothing in the dex knows about ads.
 * This polls the page with a small read-only script, puts an opaque native view over the
 * WebView while an ad video is playing, and takes it away when the ad stops.
 *
 * Deliberate limits:
 *  - The ad is never skipped, sped up, blocked or reported as watched. Finishing the pod is
 *    what unlocks the session on Microsoft's side, so it runs normally under the slate.
 *  - No JavaScript interface is exposed to the page. Native code asks, the page answers.
 *  - The script only runs on play.xbox.com and www.xbox.com, never on sign-in pages.
 *  - It fails open. A playing game stream, a paused ad, a page that stops answering or a
 *    slate that has been up for too long all remove the slate.
 */
@SuppressWarnings("unused")
public final class XboxAdSlateHelper {
    private static final String TAG = "XboxAdSlate";

    private static final long POLL_LAUNCH_MS = 250;  // launching a game: ads start here
    private static final long POLL_IDLE_MS = 500;    // browsing
    private static final long POLL_GAME_MS = 1000;   // game stream running: stay out of the way
    /** Keeps the slate up across the gap between two ads in a pod. */
    private static final long HOLD_MS = 2000;
    /** The pod is about 3 minutes. Past this, assume the detector is wrong and give up. */
    private static final long MAX_SLATE_MS = 6 * 60 * 1000;
    /** Ask again if the page has not answered by now (e.g. it navigated away). */
    private static final long REPLY_TIMEOUT_MS = 5000;

    private static Poller current;

    private XboxAdSlateHelper() {
    }

    /** Called from injected smali on every page load, on the main thread. Never throws. */
    public static void attach(WebView webView) {
        try {
            if (webView == null) return;
            if (current != null) {
                if (current.webView.get() == webView) return;
                current.stop();
            }
            current = new Poller(webView);
            current.start();
            Log.i(TAG, "watching the WebView for pre-game ads");
        } catch (Throwable t) {
            Log.e(TAG, "attach failed; ads will not be covered", t);
        }
    }

    private static boolean isXboxPage(String url) {
        if (url == null) return false;
        Uri uri = Uri.parse(url);
        String host = uri.getHost();
        return "https".equals(uri.getScheme())
                && ("play.xbox.com".equals(host) || "www.xbox.com".equals(host));
    }

    private static final class Poller implements Runnable, ValueCallback<String> {
        final WeakReference<WebView> webView;
        private final Handler handler = new Handler(Looper.getMainLooper());

        private boolean stopped;
        private long delay = POLL_IDLE_MS;
        private long askedAt;       // 0 = no question outstanding
        private long lastAdAt;
        private long slateSince;    // 0 = slate is down
        private boolean gaveUp;     // MAX_SLATE_MS was hit; wait for the ad to go away
        private String lastCandidate = "";

        private FrameLayout slate;
        private TextView countdown;

        Poller(WebView view) {
            webView = new WeakReference<>(view);
        }

        void start() {
            handler.post(this);
        }

        void stop() {
            stopped = true;
            handler.removeCallbacks(this);
            hideSlate("page replaced");
        }

        @Override
        public void run() {
            if (stopped) return;
            WebView view = webView.get();
            if (view == null) {
                stop();
                return;
            }
            try {
                long now = SystemClock.elapsedRealtime();
                if (slateSince != 0) {
                    if (now - lastAdAt > HOLD_MS) {
                        hideSlate("ad ended");
                    } else if (now - slateSince > MAX_SLATE_MS) {
                        gaveUp = true;
                        hideSlate("time limit reached");
                    }
                }
                boolean waiting = askedAt != 0 && now - askedAt < REPLY_TIMEOUT_MS;
                if (!waiting && view.isShown() && isXboxPage(view.getUrl())) {
                    askedAt = now;
                    view.evaluateJavascript(
                            DETECTOR + "(" + (slateSince != 0) + ")", this);
                }
            } catch (Throwable t) {
                Log.e(TAG, "poll failed", t);
                hideSlate("error");
            }
            handler.postDelayed(this, delay);
        }

        @Override
        public void onReceiveValue(String json) {
            askedAt = 0;
            if (stopped) return;
            try {
                if (json == null || !json.startsWith("{")) return;
                JSONObject r = new JSONObject(json);
                String state = r.optString("s");
                boolean launching = r.optBoolean("launch");
                delay = "game".equals(state) ? POLL_GAME_MS
                        : launching || "ad".equals(state) ? POLL_LAUNCH_MS : POLL_IDLE_MS;

                if ("ad".equals(state)) {
                    lastAdAt = SystemClock.elapsedRealtime();
                    if (gaveUp) return;
                    if (slateSince == 0) showSlate(r);
                    updateCountdown(r.optInt("left", -1));
                    return;
                }
                gaveUp = false;
                if ("game".equals(state)) {
                    // Never leave a cover over a running game, hold time or not.
                    hideSlate("game stream started");
                } else if ("candidate".equals(state)) {
                    // Big, playing video that nothing marks as an ad. Log it once so a
                    // missed ad can be recognised from logcat and added to the detector.
                    String what = "path=" + r.optString("path") + " host=" + r.optString("host")
                            + " length=" + r.optInt("len", -1) + "s";
                    if (!what.equals(lastCandidate)) {
                        lastCandidate = what;
                        Log.i(TAG, "video left uncovered: " + what);
                    }
                }
            } catch (Throwable t) {
                Log.e(TAG, "bad reply from the page", t);
                hideSlate("error");
            }
        }

        private void showSlate(JSONObject r) {
            WebView view = webView.get();
            if (view == null) return;
            View content = view.getRootView().findViewById(android.R.id.content);
            if (!(content instanceof ViewGroup)) return;

            if (slate == null) buildSlate(view);
            if (slate.getParent() == null) {
                ((ViewGroup) content).addView(slate, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
            }
            slate.bringToFront();
            slateSince = SystemClock.elapsedRealtime();
            Log.i(TAG, "slate up: why=" + r.optString("why") + " path=" + r.optString("path")
                    + " host=" + r.optString("host") + " length=" + r.optInt("len", -1) + "s");
        }

        private void hideSlate(String reason) {
            if (slateSince == 0) return;
            long seconds = (SystemClock.elapsedRealtime() - slateSince) / 1000;
            slateSince = 0;
            if (slate != null && slate.getParent() instanceof ViewGroup) {
                ((ViewGroup) slate.getParent()).removeView(slate);
            }
            Log.i(TAG, "slate down after " + seconds + "s: " + reason);
        }

        private void updateCountdown(int left) {
            if (countdown == null) return;
            countdown.setText(left < 0 ? ""
                    : "This ad: " + left / 60 + ":" + (left % 60 < 10 ? "0" : "") + left % 60);
        }

        private void buildSlate(WebView view) {
            slate = new FrameLayout(view.getContext());
            slate.setBackgroundColor(Color.BLACK);
            // Stays out of focus and touch so the remote and controller still reach the app.
            slate.setFocusable(false);
            slate.setClickable(false);

            TextView title = text(view, 28, Color.WHITE);
            title.setText("Ad break");
            TextView body = text(view, 18, 0xFFB0B0B0);
            body.setText("Covered and muted. Your game starts when it ends.");
            countdown = text(view, 18, 0xFFB0B0B0);

            float dp = view.getResources().getDisplayMetrics().density;
            slate.addView(title, centered((int) (-44 * dp)));
            slate.addView(body, centered(0));
            slate.addView(countdown, centered((int) (36 * dp)));
        }

        private static TextView text(WebView view, int sp, int color) {
            TextView t = new TextView(view.getContext());
            t.setTextSize(sp);
            t.setTextColor(color);
            t.setGravity(Gravity.CENTER);
            return t;
        }

        private static FrameLayout.LayoutParams centered(int offsetY) {
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
            p.topMargin = offsetY;
            return p;
        }
    }

    /**
     * Page-side detector: a function expression taking "is the slate up?". Looks at the
     * page's video elements, mutes an ad while it plays, and returns one of
     *   game       a WebRTC stream is playing (the game itself)
     *   ad         a large, playing, non-WebRTC video that something marks as an ad
     *   candidate  the same, but nothing marks it (could be a trailer): logged only
     *   none       nothing relevant
     *
     * What marks an ad ("why"):
     *   title  Google IMA's own title="Advertisement" on its video element
     *   host   the video file comes from a known ad server
     *   route  it plays on /launch/, the page between choosing a game and playing it.
     *          The app's js/index.js maps the old /play/launch/... links to this path.
     *   label  the page shows "Ad 1 of 3" or "Advertisement" while it plays
     *
     * Muting uses the element's normal muted flag, which the ad player can see and report
     * truthfully. The previous value is put back once the slate is down, or straight away
     * if the element is reused for the game stream.
     */
    static final String DETECTOR = ""
        + "(function(masking){"
        + "var W=innerWidth,H=innerHeight,HOSTS=/(^|\\.)(doubleclick\\.net|2mdn\\.net|"
        +     "googlesyndication\\.com|adnxs\\.com|msads\\.net|innovid\\.com|"
        +     "flashtalking\\.com|springserve\\.com|fwmrm\\.net)$/i;"
        + "var path=location.pathname,launch=/(^|\\/)launch(\\/|$)/.test(path);"
        + "var out={s:'none',launch:launch},vids=[];"
        + "function collect(doc,depth){"
        +   "vids.push.apply(vids,doc.querySelectorAll('video'));"
        +   "if(depth<2)doc.querySelectorAll('iframe').forEach(function(f){"
        +     "try{if(f.contentDocument)collect(f.contentDocument,depth+1)}catch(e){}})}"
        + "collect(document,0);"
        + "function restore(v){if('__slateMuted' in v){v.muted=v.__slateMuted;delete v.__slateMuted}}"
        + "function isStream(v){return Object.prototype.toString.call(v.srcObject)"
        +     "==='[object MediaStream]'}"
        + "var game=false,ad=null,why='',other=null;"
        + "vids.forEach(function(v){"
        +   "var on=!v.paused&&!v.ended&&v.readyState>=2;"
        +   "if(isStream(v)){restore(v);if(on&&v.videoWidth>0)game=true;return}"
        +   "var r=v.getBoundingClientRect(),"
        +     "w=Math.min(r.right,W)-Math.max(r.left,0),h=Math.min(r.bottom,H)-Math.max(r.top,0);"
        +   "var big=w>0&&h>0&&w*h>=W*H*0.5;"
        +   "if(!on||!big){if(!masking)restore(v);return}"
        +   "var host='';try{host=new URL(v.currentSrc).hostname}catch(e){}"
        +   "var m=/advertisement/i.test(v.title||'')?'title':HOSTS.test(host)?'host':"
        +     "launch?'route':'';"
        +   "if(!m&&!v.loop){var t=(v.ownerDocument.body.innerText||'').slice(0,4000);"
        +     "if(/\\bad\\s*\\d+\\s*(of|\\/)\\s*\\d+|\\badvertisement\\b/i.test(t))m='label'}"
        +   "var info={v:v,host:host};"
        +   "if(m){if(!ad){ad=info;why=m}"
        +     "if(!('__slateMuted' in v))v.__slateMuted=v.muted;v.muted=true}"
        +   "else{if(!masking)restore(v);if(!v.loop&&!v.muted)other=info}});"
        + "if(game){out.s='game';vids.forEach(restore);return out}"
        + "var hit=ad||other;if(!hit)return out;"
        + "out.s=ad?'ad':'candidate';out.why=why;out.host=hit.host;"
        // First path segment only: the rest names the game being played.
        + "out.path='/'+(path.split('/')[1]||'');"
        + "var d=hit.v.duration;if(isFinite(d)){out.len=Math.round(d);"
        +   "out.left=Math.max(0,Math.ceil(d-hit.v.currentTime))}"
        + "return out})";
}
