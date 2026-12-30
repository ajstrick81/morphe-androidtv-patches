package ajstrick81.morphe.patches.tubi.ads

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

// ===========================================================================
// Tubi seams matched by shape (first needed for 10.49.5000).
//
// Tubi's R8 setup changed between 10.40 and 10.49: obfuscated classes moved to
// the root package (Fp/C$c -> knk$b), lambda names were shortened, and Kotlin's
// parameter-check strings and most log strings were removed. Six of the hooks
// in Fingerprints.kt lost their anchor at once.
//
// These replacements use what R8 leaves alone: names of kept classes, method
// signatures over kept types, and the .source file name. They hold no
// obfuscated name, so they don't need re-pinning on every release.
//
// SkipAdsPatch tries the Fingerprints.kt anchor first and these second, so the
// device-tested 10.40.5000 build keeps exactly the hooks it was tested with.
// ===========================================================================

private const val FOX_IMA_AD_LISTENERS =
    "Lcom/fox/android/video/player/api/ima/listeners/FoxImaAdListeners;"
private const val ADS_PLAY_DELEGATE = "Lcom/tubi/android/ads/adplay/AdsPlayDelegate;"
private const val ADS_FETCHER_INTERFACE = "Lcom/tubitv/ad/api/PlayerAdsFetcherInterface;"
private const val RAINMAKER_INTERFACE = "Lcom/tubitv/common/api/interfaces/RainmakerInterface;"
private const val VIDEO_API = "Lcom/tubitv/core/api/models/VideoApi;"

private fun Method.parameterNames() = parameterTypes.map { it.toString() }

private fun Method.references() =
    implementation?.instructions?.mapNotNull { (it as? ReferenceInstruction)?.reference }.orEmpty()

// The lambda bodies are private; R8 also leaves a public static accessor with the same
// parameters that only forwards to them.
private fun Method.isPrivateStatic() =
    AccessFlags.PRIVATE.isSet(accessFlags) && AccessFlags.STATIC.isSet(accessFlags)

// Hook 1 — the IMA ad-event lambda body: private static (FoxImaAdListeners, AdEvent)V.
// 10.49.5000: adEventListener_delegate$lambda$0$0.
internal object FoxImaAdEventListenerByShapeFingerprint : Fingerprint(
    definingClass = FOX_IMA_AD_LISTENERS,
    returnType = "V",
    custom = { method, _ ->
        method.isPrivateStatic() && method.parameterNames() ==
            listOf(FOX_IMA_AD_LISTENERS, "Lcom/google/ads/interactivemedia/v3/api/AdEvent;")
    },
)

// Hook 2 — the ads-loaded lambda body: private static (FoxImaAdListeners, AdsManagerLoadedEvent)V.
// 10.49.5000: adsLoadedListener_delegate$lambda$0$0.
internal object FoxImaAdsLoadedListenerByShapeFingerprint : Fingerprint(
    definingClass = FOX_IMA_AD_LISTENERS,
    returnType = "V",
    custom = { method, _ ->
        method.isPrivateStatic() && method.parameterNames() ==
            listOf(FOX_IMA_AD_LISTENERS, "Lcom/google/ads/interactivemedia/v3/api/AdsManagerLoadedEvent;")
    },
)

// Hooks 4 + 10 — ImagePauseAds: the suspend function that asks for a pause ad and
// downloads its image. 10.49.5000: ImagePauseAds.a(VideoApi, long, Continuation).
//
// 10.49 reworked pause ads. Besides the single image there is now a rotation of
// several ads (remote config "rotationalPauseAds..."), with its own show method, so
// 10.40's one render method is gone. Both kinds still fetch through this function,
// and its own "request failed" and "no creatives" paths return null, which both
// callers already treat as "no ad to show". Returning null at entry takes that path,
// and no ad request is sent.
//
// Two other methods share the signature (the raw request and the rotation wrapper);
// only this one logs "fetch_pause_ads".
internal object TubiPauseAdFetchFingerprint : Fingerprint(
    definingClass = "Lcom/tubitv/features/player/presenters/pauseads/ImagePauseAds;",
    returnType = "Ljava/lang/Object;",
    custom = { method, _ ->
        val parameters = method.parameterNames()
        parameters.size == 3 && parameters[0] == VIDEO_API && parameters[1] == "J" &&
            method.references().any { (it as? StringReference)?.string == "fetch_pause_ads" }
    },
)

// Hooks 7 + 8 — TvWebFragment's WebViewClient. 10.49.5000: knk$b.
// WebViewFragment.kt and Braze have clients with the same methods; the source file
// name tells them apart.
private fun tvWebClientMethod(name: String, vararg parameters: String) =
    { method: Method, classDef: com.android.tools.smali.dexlib2.iface.ClassDef ->
        classDef.sourceFile == "TvWebFragment.kt" &&
            classDef.superclass == "Landroid/webkit/WebViewClient;" &&
            method.name == name &&
            method.parameterNames() == parameters.toList()
    }

internal object TubiWebClientInterceptByShapeFingerprint : Fingerprint(
    returnType = "Landroid/webkit/WebResourceResponse;",
    custom = tvWebClientMethod(
        "shouldInterceptRequest",
        "Landroid/webkit/WebView;",
        "Landroid/webkit/WebResourceRequest;",
    ),
)

internal object TubiWebClientPageFinishedByShapeFingerprint : Fingerprint(
    returnType = "V",
    custom = tvWebClientMethod(
        "onPageFinished",
        "Landroid/webkit/WebView;",
        "Ljava/lang/String;",
    ),
)

// Hook 9 — the Rainmaker ad-break fetch: the PlayerAdsFetcherInterface method that
// calls RainmakerInterface.suspendGetAdBreaks. 10.49.5000: bjg.q.
internal object RainmakerAdBreaksFetchFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    custom = { method, classDef ->
        classDef.interfaces.any { it.toString() == ADS_FETCHER_INTERFACE } &&
            method.references().any {
                it is MethodReference && it.definingClass == RAINMAKER_INTERFACE &&
                    it.name == "suspendGetAdBreaks"
            }
    },
)

// Hook 11 — the AdsPlayDelegate that builds the media3 AdPlaybackState from the
// title's cue points. 10.49.5000: vdk.a (TubiAdsPlayDelegate.kt).
// Two more classes implement the interface but only pass the call on; this is the
// one that creates the object it returns.
internal object TubiCuePointsByShapeFingerprint : Fingerprint(
    custom = { method, classDef ->
        classDef.interfaces.any { it.toString() == ADS_PLAY_DELEGATE } &&
            method.parameterNames() == listOf(
                "Lcom/tubi/android/player/core/player/PlayerHandlerScope;",
                "Ljava/lang/Object;",
                "[J",
            ) &&
            method.implementation?.instructions?.any {
                it.opcode == Opcode.NEW_INSTANCE &&
                    (it as ReferenceInstruction).reference.toString() == method.returnType
            } == true
    },
)
