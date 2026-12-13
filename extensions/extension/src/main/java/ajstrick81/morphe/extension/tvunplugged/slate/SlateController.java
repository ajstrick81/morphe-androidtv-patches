package ajstrick81.morphe.extension.tvunplugged.slate;

import android.app.Activity;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * YouTube TV (com.google.android.youtube.tvunplugged) live ad-break slate.
 *
 * <p>YouTube TV stitches live ads into the stream on the server, so they can't be
 * removed in the app. This masks them: a full-screen looping slate covers the
 * picture and the channel's audio is silenced, while the live stream keeps
 * playing underneath so it lines up with the live edge when the slate drops.
 *
 * <p>How it fits Cobalt (proven on an onn 4K Plus with the 2026-09 prototype):
 * <ul>
 *   <li>Cobalt takes the activity window's surface and draws its whole UI with
 *       GL, so a normal View or TextureView on top never renders. The slate is its
 *       own {@link SurfaceView} with {@code setZOrderOnTop(true)}.</li>
 *   <li>The channel audio is muted by zero-filling the PCM that
 *       {@code dev.cobalt.media.AudioTrackBridge.write} hands to AudioTrack
 *       ({@link #muteBytes}/{@link #muteFloats}).</li>
 *   <li>The slate plays through {@link LoopPlayer} (MediaCodec + AudioTrack), which
 *       loops without a hitch and never requests audio focus. (The prototype's
 *       VideoView did, and Cobalt then paused the live stream.)</li>
 * </ul>
 *
 * <p>Controls: hold OK for one second to show or hide the slate (with the slate
 * down, a short tap is passed to the player unchanged). While it's showing, a
 * short OK or Up/Down opens the scene tiles ({@link ScenePicker}), Left/Right
 * switch scenes directly, and Back hides it. The chosen scene is remembered.
 * {@link #setBreakActive} is the hook for an automatic ad-break trigger.
 *
 * <p>Clips are bundled in the APK under {@code assets/morphe_slates/} by the
 * patch: {@code <order>_<name>.mp4} loops; {@code <order>_<name>.intro.mp4}
 * plays once and then {@code <order>_<name>.hold.mp4} loops. Nothing is fetched
 * from the network.
 */
@SuppressWarnings("unused")
public final class SlateController {

    private static final String TAG = "MorpheYttvSlate";
    private static final String ASSET_DIR = "morphe_slates";
    private static final long LONG_PRESS_MS = 1000L;

    /** Read by the AudioTrackBridge.write hooks on Cobalt's audio thread. */
    private static volatile boolean sMuted;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static WeakReference<Activity> sActivity = new WeakReference<>(null);
    private static SurfaceView sView;
    private static boolean sSurfaceReady;
    private static LoopPlayer sPlayer;
    private static final List<Scene> sScenes = new ArrayList<>();
    private static int sIndex;
    private static boolean sShown;

    // Key handling state (main thread only).
    private static boolean sSynthesizing;
    /** Key whose DOWN the tiles used; its UP is dropped so it can't act a second time. */
    private static int sSwallowUp = -1;
    private static boolean sLongPressFired;

    private SlateController() {
    }

    private static final class Scene {
        final String name;
        String loop;   // asset name of the looping clip
        String intro;  // optional, played once before `loop`

        Scene(String name) {
            this.name = name;
        }
    }

    // ── Hooks ───────────────────────────────────────────────────────────────

    /** CobaltActivity.onCreate (first instruction). Attaches after onCreate returns. */
    public static void onActivityCreate(final Activity activity) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                attach(activity);
            }
        });
    }

    /**
     * The activity's dispatchKeyEvent (first instruction). Returns the event to let
     * the app handle it, or null to consume it.
     */
    public static KeyEvent onKey(Activity activity, KeyEvent event) {
        if (sSynthesizing || event == null || sView == null || sActivity.get() != activity) {
            return event;
        }
        final int code = event.getKeyCode();
        final int action = event.getAction();

        // Test hook: the red colour key (adb shell input keyevent 183) toggles.
        if (code == KeyEvent.KEYCODE_PROG_RED) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                toggle();
            }
            return null;
        }

        if (action == KeyEvent.ACTION_UP && code == sSwallowUp) {
            sSwallowUp = -1;
            return null;
        }

        // Scene tiles are open: arrows move, OK picks, Back closes.
        if (ScenePicker.isOpen()) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                    ScenePicker.move(-1);
                } else if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    ScenePicker.move(1);
                } else if (code == KeyEvent.KEYCODE_DPAD_UP) {
                    ScenePicker.moveRow(-1);
                } else if (code == KeyEvent.KEYCODE_DPAD_DOWN) {
                    ScenePicker.moveRow(1);
                } else if (code == KeyEvent.KEYCODE_DPAD_CENTER
                        || code == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0) {
                        selectScene(ScenePicker.selected());
                        ScenePicker.close();
                        sSwallowUp = code;
                    }
                }
            } else if (action == KeyEvent.ACTION_UP && code == KeyEvent.KEYCODE_BACK) {
                ScenePicker.close();
            }
            return null;
        }

        if (sShown) {
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (action == KeyEvent.ACTION_DOWN) {
                    switchScene(code == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                }
                return null;
            }
            // Up or Down opens the scene tiles.
            if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    openPicker();
                    sSwallowUp = code;
                }
                return null;
            }
            if (code == KeyEvent.KEYCODE_BACK) {
                if (action == KeyEvent.ACTION_UP) {
                    hide();
                }
                return null;
            }
        }

        if (code != KeyEvent.KEYCODE_DPAD_CENTER) {
            return event;
        }

        // OK: hold one second to toggle; a short tap goes to the player unchanged.
        if (action == KeyEvent.ACTION_DOWN) {
            if (event.getRepeatCount() == 0) {
                sLongPressFired = false;
            } else if (!sLongPressFired
                    && event.getEventTime() - event.getDownTime() >= LONG_PRESS_MS) {
                sLongPressFired = true;
                toggle();
            }
            return null;
        }
        if (action == KeyEvent.ACTION_UP) {
            if (sLongPressFired
                    || event.getEventTime() - event.getDownTime() >= LONG_PRESS_MS) {
                if (!sLongPressFired) {
                    toggle();
                }
                sLongPressFired = false;
                return null;
            }
            // Short tap while the slate is up opens the scene tiles. (Sending it to the
            // player would pause the live stream behind the slate.)
            if (sShown) {
                openPicker();
                return null;
            }
            // Short tap: replay the DOWN we held back, then let this UP through.
            sSynthesizing = true;
            try {
                activity.dispatchKeyEvent(new KeyEvent(event.getDownTime(), event.getDownTime(),
                        KeyEvent.ACTION_DOWN, code, 0, event.getMetaState(),
                        event.getDeviceId(), event.getScanCode(), event.getFlags(),
                        event.getSource()));
            } finally {
                sSynthesizing = false;
            }
            return event;
        }
        return event;
    }

    /** AudioTrackBridge.write([BIJ)I (first instruction). */
    public static void muteBytes(byte[] pcm) {
        if (sMuted && pcm != null) {
            Arrays.fill(pcm, (byte) 0);
        }
    }

    /** AudioTrackBridge.write([FI)I (first instruction). */
    public static void muteFloats(float[] pcm) {
        if (sMuted && pcm != null) {
            Arrays.fill(pcm, 0f);
        }
    }

    // ── Public control (manual toggle now, automatic trigger later) ────────

    /** Show the slate when a break starts, hide it when it ends. Any thread. */
    public static void setBreakActive(final boolean active) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (active) {
                    show();
                } else {
                    hide();
                }
            }
        });
    }

    public static boolean isShowing() {
        return sShown;
    }

    // ── Internals (main thread) ─────────────────────────────────────────────

    private static void attach(Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        if (sView != null && sActivity.get() == activity) {
            return;
        }
        loadScenes(activity.getAssets());
        if (sScenes.isEmpty()) {
            Log.w(TAG, "no slate clips in assets/" + ASSET_DIR + "; slate disabled");
            return;
        }
        restoreScene(activity);

        sShown = false;
        sMuted = false;
        releasePlayer();
        sSurfaceReady = false;

        SurfaceView view = new SurfaceView(activity);
        view.setZOrderOnTop(true);
        view.setFocusable(false);
        view.setFocusableInTouchMode(false);
        view.setVisibility(View.GONE);
        view.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                sSurfaceReady = true;
                if (sShown) {
                    startScene();
                }
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                sSurfaceReady = false;
                releasePlayer();
            }
        });
        activity.addContentView(view, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        sView = view;
        sActivity = new WeakReference<>(activity);
        Log.i(TAG, "attached: " + sScenes.size() + " slate scene(s)");
    }

    private static void loadScenes(AssetManager assets) {
        sScenes.clear();
        String[] files;
        try {
            files = assets.list(ASSET_DIR);
        } catch (IOException e) {
            files = null;
        }
        if (files == null) {
            return;
        }
        Arrays.sort(files);
        for (String file : files) {
            if (!file.endsWith(".mp4")) {
                continue;
            }
            String base = file.substring(0, file.length() - 4);
            String role = "loop";
            if (base.endsWith(".intro")) {
                role = "intro";
                base = base.substring(0, base.length() - 6);
            } else if (base.endsWith(".hold")) {
                base = base.substring(0, base.length() - 5);
            }
            Scene scene = null;
            for (Scene s : sScenes) {
                if (s.name.equals(base)) {
                    scene = s;
                    break;
                }
            }
            if (scene == null) {
                scene = new Scene(base);
                sScenes.add(scene);
            }
            if (role.equals("intro")) {
                scene.intro = file;
            } else {
                scene.loop = file;
            }
        }
        // A scene needs something to loop.
        for (int i = sScenes.size() - 1; i >= 0; i--) {
            if (sScenes.get(i).loop == null) {
                sScenes.remove(i);
            }
        }
        if (sIndex >= sScenes.size()) {
            sIndex = 0;
        }
    }

    private static void toggle() {
        if (sShown) {
            hide();
        } else {
            show();
        }
    }

    private static void show() {
        if (sView == null || sShown) {
            return;
        }
        sShown = true;
        sMuted = true;
        sView.setVisibility(View.VISIBLE);
        if (sSurfaceReady) {
            startScene();
        }
        Log.i(TAG, "slate shown: " + sScenes.get(sIndex).name);
    }

    private static void hide() {
        if (sView == null || !sShown) {
            return;
        }
        sShown = false;
        sMuted = false;
        ScenePicker.close();
        releasePlayer();
        sView.setVisibility(View.GONE);
        Log.i(TAG, "slate hidden");
    }

    private static void switchScene(int delta) {
        if (sScenes.isEmpty()) {
            return;
        }
        selectScene((sIndex + delta + sScenes.size()) % sScenes.size());
    }

    private static void selectScene(int index) {
        if (index < 0 || index >= sScenes.size()) {
            return;
        }
        boolean changed = index != sIndex;
        sIndex = index;
        saveScene();
        if (changed && sShown && sSurfaceReady) {
            startScene();
        }
        Log.i(TAG, "slate scene: " + sScenes.get(sIndex).name);
    }

    private static void openPicker() {
        Activity activity = sActivity.get();
        if (activity == null || sScenes.isEmpty()) {
            return;
        }
        List<String> names = new ArrayList<>();
        List<String> previews = new ArrayList<>();
        for (Scene s : sScenes) {
            names.add(s.name);
            // The loop clip's first frame represents the scene (for the sunrise, that's
            // the risen sun).
            previews.add(ASSET_DIR + "/" + s.loop);
        }
        ScenePicker.open(activity, names, previews, sIndex);
    }

    private static final String PREFS = "morphe_yttv_slate";
    private static final String PREF_SCENE = "scene";

    private static void saveScene() {
        Activity activity = sActivity.get();
        if (activity == null || sScenes.isEmpty()) {
            return;
        }
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit()
                .putString(PREF_SCENE, sScenes.get(sIndex).name).apply();
    }

    private static void restoreScene(Activity activity) {
        String saved = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
                .getString(PREF_SCENE, null);
        for (int i = 0; i < sScenes.size(); i++) {
            if (sScenes.get(i).name.equals(saved)) {
                sIndex = i;
                return;
            }
        }
    }

    private static void startScene() {
        releasePlayer();
        Activity activity = sActivity.get();
        if (activity == null || sView == null || sScenes.isEmpty()) {
            return;
        }
        Scene scene = sScenes.get(sIndex);
        try {
            LoopPlayer.Source intro = scene.intro != null ? source(activity, scene.intro) : null;
            LoopPlayer player = new LoopPlayer(sView.getHolder().getSurface(), intro,
                    source(activity, scene.loop));
            player.start();
            sPlayer = player;
        } catch (Exception e) {
            Log.w(TAG, "slate clip failed: " + scene.name, e);
            releasePlayer();
        }
    }

    /**
     * Plays straight from the APK when the clip is stored uncompressed. If the APK
     * stored it compressed, it is copied once to the app's no-backup dir.
     */
    private static LoopPlayer.Source source(Activity activity, String asset)
            throws IOException {
        String path = ASSET_DIR + "/" + asset;
        try {
            activity.getAssets().openFd(path).close();  // throws if stored compressed
            return new LoopPlayer.Source(activity.getAssets(), path);
        } catch (IOException compressed) {
            // fall through to the copy
        }
        File dir = new File(activity.getNoBackupFilesDir(), ASSET_DIR);
        File out = new File(dir, asset);
        if (!out.isFile()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File tmp = new File(dir, asset + ".tmp");
            InputStream in = activity.getAssets().open(path);
            try {
                OutputStream os = new FileOutputStream(tmp);
                try {
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                    }
                } finally {
                    os.close();
                }
            } finally {
                in.close();
            }
            if (!tmp.renameTo(out)) {
                throw new IOException("could not store " + out);
            }
            Log.i(TAG, "copied compressed clip to " + out);
        }
        return new LoopPlayer.Source(out.getAbsolutePath());
    }

    private static void releasePlayer() {
        LoopPlayer player = sPlayer;
        sPlayer = null;
        if (player != null) {
            try {
                player.release();
            } catch (Exception ignored) {
            }
        }
    }
}
