package ajstrick81.morphe.extension.mediasetspain.ads;

import android.util.Log;

/**
 * Mediaset Infinity España (com.mitelelite) — "Skip ads" hooks.
 *
 * Called only from smali injected by mediasetspain/ads/SkipAdsPatch.kt. Each method
 * logs what the hook did (local logcat only, tag "MediasetSpainAds") so a tester can
 * confirm the patch is active, then gives the hook its answer.
 */
@SuppressWarnings("unused")
public final class MediasetSpainAds {
    private static final String TAG = "MediasetSpainAds";

    private static boolean loggedProvider;

    private MediasetSpainAds() {
    }

    /**
     * Replaces AdProviderConfig.enabled(): the player kit then takes its own
     * "ads disabled" branch and plays the content directly.
     */
    public static Boolean adProviderEnabled() {
        // Read on every play request; log the first time only, then at debug level.
        if (!loggedProvider) {
            loggedProvider = true;
            Log.i(TAG, "IMA ad provider disabled (AdProviderConfig.enabled -> false)");
        } else {
            Log.d(TAG, "IMA ad provider disabled");
        }
        return Boolean.FALSE;
    }

    /** Called instead of showing the app-open ad. */
    public static void skippedOpenAppAd() {
        Log.i(TAG, "skipped the app-open ad");
    }

    /** Called instead of posting a page interstitial. */
    public static void skippedInterstitial() {
        Log.i(TAG, "skipped an interstitial ad");
    }
}
