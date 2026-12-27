package ajstrick81.morphe.extension.youtubetv.gms;

import java.lang.reflect.Method;

/**
 * Runtime GmsCore (MicroG-RE) availability check for YouTube Android TV.
 *
 * Ported from Morphe mobile:
 *   extensions/shared-youtube/library/.../GmsCoreSupportPatch.java
 *
 * Called from injected smali at the top of CobaltActivity.onCreate() (the superclass of
 * both MainActivity and StandalonePlayerActivity) via:
 *
 *   invoke-static/range { p0 .. p0 },
 *       Lajstrick81/morphe/extension/youtubetv/gms/GmsCoreSupportPatch;->checkGmsCore(Ljava/lang/Object;)V
 *
 * WHY: a re-signed YouTube TV build dies with
 *   java.lang.SecurityException: PackageVerificationRslt: not allowed: pkg=..., sha256=...
 * because Google Play services refuses a package name/signature it does not recognise.
 * "GmsCore support" redirects every Play services string to app.morphe.android.gms, so
 * the app needs MicroG-RE 8.0 or newer instead. Without it the app's GMS-backed calls have no provider;
 * this class reports that with a Toast at start-up.
 *
 * TV-SPECIFIC ADAPTATIONS:
 * - Battery optimization check REMOVED: Android TV devices do not aggressively kill
 *   background processes, and the TV Settings UI is unsuitable for the dialog-based
 *   battery optimization whitelist flow.
 * - Dialog-based UX REPLACED with Toast-based UX: Toasts render natively on Android TV
 *   and need no D-pad navigation.
 * - Root/mounted install detection CHANGED (#382): mobile infers a mount from the package
 *   name (original name + not renamed = mounted). That does not hold on TV, where
 *   "GmsCore support" does not rename the app and a normal non-root install keeps
 *   com.google.android.youtube.tv on purpose (it replaces the stock app for leanback
 *   launch, intents and Assistant). The check now looks at the signing certificate the
 *   PackageManager reports for this package: a mounted APK still reports Google's stock
 *   certificate, a patched install never does.
 * - PackageManager check KEPT: verifies app.morphe.android.gms is installed. MicroG-RE 7.x
 *   (app.revanced.android.gms) gets its own message, because 8.0 installs next to it (#433).
 * - Content provider check KEPT: verifies MicroG's GSF content provider is running. The
 *   URI is app.morphe.android.gsf.gservices/prefix, which is also where the patch
 *   redirects the app's own content://com.google.android.gsf.gservices strings.
 *
 * REFLECTION-ONLY:
 *   The entry point takes java.lang.Object and reaches every platform type through
 *   java.lang.reflect (Activity, PackageManager, ContentResolver, Uri, Toast). The class
 *   therefore references no Android SDK symbols, and the injected descriptor stays
 *   (Ljava/lang/Object;)V. The extension module does compile against android.jar (other
 *   extensions import platform classes directly); this class is kept reflection-only so
 *   the smali hook does not need an Activity-typed signature.
 */
@SuppressWarnings({"unused", "unchecked", "rawtypes"})
public class GmsCoreSupportPatch {

    // MicroG-RE 8.0 and newer. Keep in sync with GMS_CORE_PACKAGE_NAME in
    // patches/.../youtubetv/misc/gms/GmsCoreSupportPatch.kt.
    private static final String GMS_CORE_PACKAGE_NAME = "app.morphe.android.gms";

    // MicroG-RE 7.x and older, which this build can't use.
    private static final String OLD_GMS_CORE_PACKAGE_NAME = "app.revanced.android.gms";

    // SHA-1 of the stock YouTube Android TV signing certificate (CN=ytandroidtv,
    // O=Google Inc.). Same value as SPOOFED_PACKAGE_SIGNATURE in
    // patches/.../youtubetv/misc/gms/GmsCoreSupportPatch.kt; keep the two in sync.
    private static final String STOCK_SIGNATURE_SHA1 = "61226bdb57cc32c8a2a9ef71f7bc9548e95dcc0b";

    // PackageManager.GET_SIGNATURES. Deprecated in API 28 but still returns the current
    // signer for single-signer apps on every API level this app supports.
    private static final int GET_SIGNATURES = 0x40;

    // MicroG's GSF services content provider authority
    private static final String GMS_CORE_PROVIDER = "content://app.morphe.android.gsf.gservices/prefix";

    // Where to get MicroG-RE. Only shown in a Toast; the patch never downloads anything.
    private static final String MICROG_DOWNLOAD_URL = "https://github.com/MorpheApp/MicroG-RE/releases/latest";

    /**
     * Called from injected smali at the top of CobaltActivity.onCreate().
     *
     * Checks:
     * 1. Root/mounted install detection (warns if GmsCore support was used with root install)
     * 2. MicroG-RE 8.0+ installation (shows the download URL if it is missing or only 7.x is there)
     * 3. MicroG background service health (via its GSF content provider)
     *
     * TV-specific: the battery optimization check is SKIPPED.
     *
     * @param activity The activity instance (passed from smali via p0), typed as Object so
     *                 no android.app.Activity import is needed.
     */
    public static void checkGmsCore(Object activity) {
        if (activity == null) return;

        // Check 1: Detect root/mounted install (#382)
        // A mounted APK runs under the stock install's package record, so the
        // PackageManager still reports Google's signing certificate. A patched APK
        // installed normally (renamed by "Clone YouTube" or not) carries the patcher's
        // certificate. Package name is NOT a mount indicator on TV: non-root installs
        // keep com.google.android.youtube.tv whenever "Clone YouTube" is off.
        if (isMountedInstall(activity)) {
            showToast(activity,
                "Do not include 'GmsCore support' patch with root install. " +
                "Please repatch the APK without GmsCore support.");
            return;
        }

        // Check 2: Verify MicroG-RE 8.0 or newer is installed
        if (!isInstalled(activity, GMS_CORE_PACKAGE_NAME)) {
            showToast(activity,
                (isInstalled(activity, OLD_GMS_CORE_PACKAGE_NAME)
                    ? "Your MicroG is too old. Install MicroG 8.0 or newer next to it: "
                    : "MicroG 8.0 or newer is not installed. Download it from: ")
                + MICROG_DOWNLOAD_URL);
            return;
        }

        // Check 3: Verify MicroG background service is running
        if (!isGmsCoreServiceRunning(activity)) {
            showToast(activity,
                "MicroG RE is installed but not running. " +
                "Please launch MicroG RE and complete the initial setup. " +
                "If the issue persists, reinstall MicroG RE.");
            return;
        }

        // TV-SPECIFIC: Battery optimization check REMOVED.
        // TVs do not aggressively kill background processes, and the TV Settings UI is
        // unsuitable for the dialog-based battery optimization flow that the mobile patch
        // uses (PowerManager.isIgnoringBatteryOptimizations() +
        // Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).
        // All checks passed — GmsCore is ready.
    }

    // ── Root/mounted install check ──────────────────────────────────────────

    /**
     * True when the PackageManager reports the stock Google certificate for this app's
     * own package, which only happens when the patched APK is mounted over the stock
     * install (root). Reflectively calls:
     *   1. Activity.getPackageManager() / Activity.getPackageName()
     *   2. PackageManager.getPackageInfo(String, GET_SIGNATURES) → PackageInfo
     *   3. PackageInfo.signatures[i].toByteArray() → SHA-1
     *
     * Fails open: any error returns false, so a lookup problem can never produce the
     * root-install warning on a normal install.
     */
    private static boolean isMountedInstall(Object activity) {
        try {
            Object pm = activity.getClass().getMethod("getPackageManager").invoke(activity);
            Object packageName = activity.getClass().getMethod("getPackageName").invoke(activity);
            if (pm == null || packageName == null) return false;

            Object info = pm.getClass()
                .getMethod("getPackageInfo", String.class, int.class)
                .invoke(pm, packageName, GET_SIGNATURES);
            if (info == null) return false;

            Object signatures = info.getClass().getField("signatures").get(info);
            if (!(signatures instanceof Object[])) return false;

            for (Object signature : (Object[]) signatures) {
                if (signature == null) continue;
                byte[] cert = (byte[]) signature.getClass().getMethod("toByteArray").invoke(signature);
                if (STOCK_SIGNATURE_SHA1.equals(sha1Hex(cert))) return true;
            }
            return false;
        } catch (Throwable e) {
            return false;
        }
    }

    private static String sha1Hex(byte[] data) throws Exception {
        byte[] digest = java.security.MessageDigest.getInstance("SHA-1").digest(data);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    // ── MicroG installation check ───────────────────────────────────────────

    /**
     * True when the package is installed and visible to this app (the patch adds both
     * MicroG packages to the manifest's queries element).
     *
     * Uses reflection to obtain the PackageManager and query for the package.
     */
    private static boolean isInstalled(Object activity, String packageName) {
        try {
            // Activity.getPackageManager() → PackageManager
            Method getPackageManager = activity.getClass().getMethod("getPackageManager");
            Object pm = getPackageManager.invoke(activity);
            if (pm == null) return false;

            // PackageManager.getPackageInfo(String, int) → PackageInfo
            Method getPackageInfo = pm.getClass().getMethod(
                "getPackageInfo", String.class, int.class
            );
            Object info = getPackageInfo.invoke(pm, packageName, 0);
            return info != null;
        } catch (Exception e) {
            // NameNotFoundException or any reflection failure → not installed
            return false;
        }
    }

    // ── MicroG background service check ─────────────────────────────────────

    /**
     * Verifies that MicroG's GSF content provider is reachable, which means MicroG is
     * running and allowed to serve the app.
     *
     * Reflectively calls:
     *   1. Activity.getContentResolver() → ContentResolver
     *   2. Uri.parse(String) → Uri (the constant is a full content:// URI, not an authority)
     *   3. ContentResolver.acquireContentProviderClient(Uri) → ContentProviderClient
     *   4. ContentProviderClient.close()
     */
    private static boolean isGmsCoreServiceRunning(Object activity) {
        try {
            // Activity.getContentResolver() → ContentResolver
            Method getContentResolver = activity.getClass().getMethod("getContentResolver");
            Object resolver = getContentResolver.invoke(activity);
            if (resolver == null) return false;

            // acquireContentProviderClient(Uri), not the String overload: the String form
            // takes an authority ("app.morphe.android.gsf.gservices"), while this constant
            // is a full URI. Passing the URI to the String overload returns null on every
            // launch, which would report "MicroG not running" even when it is.
            Class<?> uriClass = Class.forName("android.net.Uri");
            Object uri = uriClass.getMethod("parse", String.class).invoke(null, GMS_CORE_PROVIDER);
            Method acquireClient = resolver.getClass().getMethod(
                "acquireContentProviderClient", uriClass
            );
            Object client = acquireClient.invoke(resolver, uri);

            if (client != null) {
                // ContentProviderClient.close()
                Method close = client.getClass().getMethod("close");
                close.invoke(client);
                return true;
            }
            return false;
        } catch (Exception e) {
            // SecurityException (signature spoof mismatch) or any other failure →
            // MicroG is not running or not properly configured
            return false;
        }
    }

    // ── Toast display ───────────────────────────────────────────────────────

    /**
     * Shows a Toast message on Android TV using reflection.
     *
     * Toast-based UX is preferred over dialog-based UX on TV because:
     * - Toasts render natively on Android TV
     * - They don't require directional navigation (D-pad)
     * - They auto-dismiss without user interaction
     *
     * The Toast is posted to the UI thread via Activity.runOnUiThread().
     */
    private static void showToast(Object activity, String message) {
        try {
            // Post to UI thread via Activity.runOnUiThread(Runnable)
            Method runOnUiThread = activity.getClass().getMethod(
                "runOnUiThread", Runnable.class
            );

            runOnUiThread.invoke(activity, (Runnable) () -> {
                try {
                    // Toast.makeText(Context, CharSequence, int) → Toast
                    Class<?> toastClass = Class.forName("android.widget.Toast");
                    Method makeText = toastClass.getMethod(
                        "makeText",
                        Class.forName("android.content.Context"),
                        CharSequence.class,
                        int.class
                    );

                    // Toast.LENGTH_LONG = 1
                    Object toast = makeText.invoke(null, activity, message, 1);

                    // Toast.show()
                    Method show = toastClass.getMethod("show");
                    show.invoke(toast);
                } catch (Exception e) {
                    // Silent fail — Toast is non-critical UX
                }
            });
        } catch (Exception e) {
            // Silent fail — Toast is non-critical UX
        }
    }
}
