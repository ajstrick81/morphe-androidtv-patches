package ajstrick81.morphe.extension.mediasetspain.ads;

import android.util.Log;

/**
 * Mediaset Infinity España TV (tv.accedo.mitele_xdk) — "Skip ads" hooks.
 *
 * Called only from smali injected by mediasetspain/ads/SkipAdsPatch.kt. Each method
 * logs what the hook did (local logcat only, tag "MediasetSpainAds") so a tester can
 * confirm the patch is active.
 */
@SuppressWarnings("unused")
public final class MediasetSpainAds {
    private static final String TAG = "MediasetSpainAds";

    private MediasetSpainAds() {
    }

    /**
     * Replaces BasePlayerFragment.preparePlayback's showPrerolls argument. False sends
     * the player down its own no-ads branch, so no IMA request is made.
     */
    public static boolean showPrerolls(boolean requested) {
        if (requested) {
            Log.i(TAG, "pre-roll/mid-roll ads off (showPrerolls true -> false)");
        } else {
            Log.d(TAG, "showPrerolls already false");
        }
        return false;
    }

    /** Called instead of playing the launch ad. */
    public static void skippedLaunchAd() {
        Log.i(TAG, "skipped the launch ad");
    }

    /** Called instead of showing the pause-screen ad. */
    public static void skippedPauseAd() {
        Log.i(TAG, "skipped a pause ad");
    }

    /** Called instead of showing the in-content banner ad. */
    public static void skippedInContentAd() {
        Log.i(TAG, "skipped an in-content banner ad");
    }
}
