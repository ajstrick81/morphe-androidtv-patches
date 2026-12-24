package ajstrick81.morphe.extension.netflix.signature;

import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Base64;
import android.util.Log;

import java.lang.reflect.Field;

/**
 * Lets a patched Netflix start under its original package name.
 *
 * <p>Netflix's native start-up code ({@code RJni_SignatureCheck.cpp} in
 * {@code libnetflix.so}) asks Android for the {@code GET_SIGNATURES} answer for
 * {@code com.netflix.ninja}, hashes each certificate, and compares the result with one
 * fixed number. If none match, it never starts the engine: no crash, just the splash
 * screen. A patched copy installed under that name is signed with the user's own key, so
 * it always fails.
 *
 * <p>The answer reaches the app as a parcel that {@link PackageInfo#CREATOR} unpacks.
 * This wraps that one object, inside this process only, and puts Netflix's certificate
 * into the answer for Netflix's own package. The certificate is public: it is in every
 * Netflix APK. Every other package keeps its real answer, and nothing outside the app
 * sees a difference.
 */
public final class NetflixSignature {

    private static final String TAG = "NFSIG";
    private static final String NETFLIX_PACKAGE = "com.netflix.ninja";

    /** Netflix's signing certificate (DER), SHA-256 36386359...82164e6b. */
    private static final String NETFLIX_CERTIFICATE =
            "MIICVjCCAb8CBEwOeNIwDQYJKoZIhvcNAQEEBQAwcjELMAkGA1UEBhMCVVMxEzARBgNVBAgTCkNhbGlmb3JuaWEx" +
            "EjAQBgNVBAcTCUxvcyBHYXRvczEWMBQGA1UEChMNTmV0ZmxpeCwgSW5jLjEMMAoGA1UECxMDUFBEMRQwEgYDVQQD" +
            "EwtQUEQgQnVpbGRlcjAeFw0xMDA2MDgxNzA3MzBaFw0zNzEwMjQxNzA3MzBaMHIxCzAJBgNVBAYTAlVTMRMwEQYD" +
            "VQQIEwpDYWxpZm9ybmlhMRIwEAYDVQQHEwlMb3MgR2F0b3MxFjAUBgNVBAoTDU5ldGZsaXgsIEluYy4xDDAKBgNV" +
            "BAsTA1BQRDEUMBIGA1UEAxMLUFBEIEJ1aWxkZXIwgZ8wDQYJKoZIhvcNAQEBBQADgY0AMIGJAoGBAKpYRP8uxGlV" +
            "i8nVwyGCFvHgg4RpPonMTLpUIZoULCm2ZfyMwH4om3xjznV2PO1e36PWqLQSfEcdUJltzxnOwboAkg0KmPJCX8AY" +
            "TcssQV9BdkOkaCcoHeV+OkGopfS8tHtsNFOPLNLEJSUKqkCDwKgPxO+M+XvzRjB7O2RNnSVPAgMBAAEwDQYJKoZI" +
            "hvcNAQEEBQADgYEAEK7Xfej7uW4fAjIIx0cYpkJBGOGdRFe1VBzBjXxS/8bE/Kpbv9AnQIT+PhKaPN1lPJ1eMKwJ" +
            "fn9XttYuPgPo4kOzTT7L3N7AiP6JBklT/FMnv6toNHstdXREo8NyKz/sB+33GVsk78bip7OoWshXo/x7Q3Naq+I8" +
            "0jVcOyfz82o=";

    private static boolean installed;

    private NetflixSignature() {
    }

    /**
     * Called from the constructor of {@code NetflixApplication}, before any other app code
     * runs. That matters: Android may cache a package answer per process, so this has to be
     * in place before the first question.
     */
    public static synchronized void install() {
        if (installed) return;
        try {
            Signature netflix = new Signature(Base64.decode(NETFLIX_CERTIFICATE, Base64.DEFAULT));
            Field creator = PackageInfo.class.getField("CREATOR");
            creator.setAccessible(true);
            creator.set(null, new NetflixCreator(PackageInfo.CREATOR, netflix));
            installed = PackageInfo.CREATOR instanceof NetflixCreator;
            Log.i(TAG, "installed=" + installed);
        } catch (Throwable t) {
            // Netflix then stays on its splash screen, so leave the reason in the log.
            Log.e(TAG, "could not install", t);
        }
    }

    private static final class NetflixCreator implements Parcelable.Creator<PackageInfo> {

        private final Parcelable.Creator<PackageInfo> original;
        private final Signature netflix;
        private boolean logged;

        NetflixCreator(Parcelable.Creator<PackageInfo> original, Signature netflix) {
            this.original = original;
            this.netflix = netflix;
        }

        @Override
        public PackageInfo createFromParcel(Parcel source) {
            PackageInfo info = original.createFromParcel(source);
            // signatures is null unless the caller asked for GET_SIGNATURES.
            if (info != null && info.signatures != null
                    && NETFLIX_PACKAGE.equals(info.packageName)) {
                info.signatures = new Signature[]{netflix};
                if (!logged) {
                    logged = true;
                    Log.i(TAG, "answered the signature question for " + NETFLIX_PACKAGE);
                }
            }
            return info;
        }

        @Override
        public PackageInfo[] newArray(int size) {
            return original.newArray(size);
        }
    }
}
