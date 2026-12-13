# ProGuard rules for the extension (all apps).
#
# Keep R8's renamed classes inside our own package (#361). The default
# proguard-android-optimize.txt turns on -allowaccessmodification, and in that
# mode R8 moves every class it renames into the top-level package as `a`, `b`,
# ... `j2`. Our extension is merged into each app's dex, and obfuscated apps
# have their own top-level `a`, `b`, `g` ... classes, so the two collide: in
# MLB 26.8.1.1 the app's `Lg;` won over our renamed Kotlin `listOf` helper and
# MlbManifestRewriter failed with NoSuchMethodError. A package only we use
# can't collide with anything in the target app.
-repackageclasses 'ajstrick81.morphe.extension.r8'

# Prime Video ATV:
#
# All three methods are called directly from patched smali via invoke-static.
# Without these rules R8 may inline or remove them since they appear
# unreferenced from the extension module's own code graph.
#
# Note: MetricsTransporter.transmit() hook uses pure inline smali to
# construct UploadResult directly — no extension method needed there.

-keep class ajstrick81.morphe.extension.primevideo.ads.SkipAdsPatch {
    public static *** skipAllMedia3AdGroups(com.google.common.collect.ImmutableMap);
    public static *** skipAllExo2AdGroups(com.google.common.collect.ImmutableMap);
    public static *** enforceAdBlock(com.android.volley.Request);
}

# Prime Video native ad-strip loader — called directly from injected smali
# in Application.onCreate via invoke-static {}. Without this rule R8 sees it
# as unreferenced (nothing in the extension's own code graph calls it) and
# would strip or rename it, breaking the loadLibrary("pvhook") call.
-keep class ajstrick81.morphe.extension.primevideo.nativehook.NativeHookLoader {
    public static void load();
}
# Peacock — existing entry
# emptyAdPlaybackState is called reflectively by the Sky SDK layer patches.
-keep class ajstrick81.morphe.extension.peacock.ads.SkipAdsPatch {
    public static *** emptyAdPlaybackState(java.lang.Object);
}

# Peacock — Layer 6: OkHttp ad CDN interceptor
# AdBlockInterceptor is instantiated by PeacockAdPatchHelper at runtime.
# Keeping the class and no-arg constructor prevents R8 from stripping it.
-keep class ajstrick81.morphe.extension.peacock.ads.AdBlockInterceptor {
    public <init>();
}

# Peacock — Layers 6/9/11: builder interceptor injection
# addAdBlockInterceptor(OkHttpClient.Builder) is called only from injected
# smali (Layer 6 shared client, Layer 9 NativeNetworkApi.<init>, Layer 11 SDK
# root client), so it must be kept explicitly — without this R8 sees it as
# unreferenced and would strip or rename it, breaking interception at runtime.
-keep class ajstrick81.morphe.extension.peacock.ads.PeacockAdPatchHelper {
    public static okhttp3.OkHttpClient$Builder addAdBlockInterceptor(okhttp3.OkHttpClient$Builder);
}
# Layer 7 — WebView shouldInterceptRequest wrapper
# wrapClient() returns a named WrappedClient instance (not an anonymous
# class — ART's verifier rejected an anonymous WebViewClient subtype here
# after extendWith()'s raw dex merge, see PeacockWebViewHelper.java). Keep
# both the entry point and the named subclass intact so R8 cannot merge,
# inline, or otherwise re-collapse it back into the unverifiable shape.
-keep class ajstrick81.morphe.extension.peacock.ads.PeacockWebViewHelper {
    public static android.webkit.WebViewClient wrapClient(android.webkit.WebViewClient);
}
-keep class ajstrick81.morphe.extension.peacock.ads.PeacockWebViewHelper$WrappedClient {
    <init>(android.webkit.WebViewClient);
    *;
}

# MLB At Bat — ad-break overlay helper. Called directly from injected smali
# via invoke-static {} in Lb6/h$d;.b(), Lb6/h$i;.onAdBreakStarted()/onAdBreakEnded().
-keep class ajstrick81.morphe.extension.mlbtv.ads.AdBreakOverlayHelper {
    public static void registerAdViewGroup(android.view.ViewGroup);
    public static void showOverlay();
    public static void hideOverlay();
}

# Twitch Android TV (Starshot/laserarray WebView) — HLS ad-segment scrubber.
# TwitchAtvWebViewHelper.wrapClient(WebViewClient) is called directly from injected
# smali via invoke-static {} at the app's WebView.setWebViewClient(...) call site.
# Keep it and the WrappedClient it returns intact so R8 can't strip/rename/merge them.
-keep class ajstrick81.morphe.extension.twitchatv.ads.TwitchAtvWebViewHelper {
    public static android.webkit.WebViewClient wrapClient(android.webkit.WebViewClient);
    public static void setSpeedEnabled();
    public static boolean onSpeedKeyEvent(int, android.view.KeyEvent);
    public static void onSpeedKeyEventVoid(int, android.view.KeyEvent);
    public static boolean onSpeedKeyEvent(android.view.KeyEvent);
    public static void onSpeedKeyEventVoid(android.view.KeyEvent);
}

# MLB At Bat — Patch 6: HLS manifest ad-segment stripper. Called directly
# from injected smali via invoke-static {} in Lr5/a;.f(Lq5/i;)J, right after
# the network response InputStream is obtained.
-keep class ajstrick81.morphe.extension.mlbtv.ads.MlbManifestRewriter {
    public static void setPendingDataSpec(java.lang.Object);
    public static java.io.InputStream wrap(java.io.InputStream);
    public static java.io.InputStream wrap(java.lang.Object, java.io.InputStream);
}

# Pluto DASH period strip — skipAdsPatch Hook 5 (see SkipAdsPatch.kt).
# PlutoDashManifestProbe.stripAdPeriods(DashManifest) is called only from injected
# smali (DashManifestParser.parse return), so R8 sees it as unreferenced and would
# strip or rename it. The media3 classes it references are provided by the app at
# runtime (compileOnly).
-keep class ajstrick81.morphe.extension.pluto.ads.PlutoDashManifestProbe {
    public static androidx.media3.exoplayer.dash.manifest.DashManifest stripAdPeriods(androidx.media3.exoplayer.dash.manifest.DashManifest);
    public static long mapResumePosition(androidx.media3.common.Player, long);
}
-dontwarn androidx.media3.exoplayer.dash.manifest.**

# Pluto v17 (Paramount+/AVIA rebuild) DASH period strip — skipAdsV17Patch Hook 1
# (see SkipAdsV17Patch.kt). filter() is called only from injected smali at
# AviaDashParser.parse, so R8 would strip or rename it. Uses only platform/XML types.
# Ported from semicoloncolonel's PlutoMpdFilter (see NOTICE).
-keep class ajstrick81.morphe.extension.pluto.ads.PlutoV17MpdFilter {
    public static java.io.InputStream filter(java.io.InputStream);
}

# Pluto LIVE ad-break mask — liveSlatePatch (see LiveSlatePatch.kt). Its @JvmStatic
# entry points are called only from injected smali, so R8 would strip/rename them.
-keep class ajstrick81.morphe.extension.pluto.ads.PlutoLiveSlateHelper {
    public static void onAdTick(java.lang.Object);
    public static void registerActivity(android.app.Activity);
    public static void unregisterActivity(android.app.Activity);
    public static void setAviaPlayer(java.lang.Object);
    public static void onStartExoplayer(java.lang.Object);
}

# HBO Max — SSAI ad-origin filter. HboAdOriginFilter.guard(Object) is called
# only from injected smali (invoke-static {} at DefaultHttpDataSource.open),
# so R8 sees it as unreferenced and would strip or rename it. Keep the class
# and the guard entry point intact.
-keep class ajstrick81.morphe.extension.hbomax.ads.HboAdOriginFilter {
    public static void guard(java.lang.Object);
}

# HBO Max — prefer the ad-free FALLBACK stream. HboStreamSelector.preferFallbackType
# is called only from injected smali (at PlayableKt.getStreamInfo), so R8 would
# strip it. Keep the class and the entry point.
-keep class ajstrick81.morphe.extension.hbomax.ads.HboStreamSelector {
    public static java.lang.Object preferFallbackType(java.lang.Object, java.lang.Object);
}

# discovery+ — same FALLBACK-stream remap, called only from injected smali.
-keep class ajstrick81.morphe.extension.discoveryplus.ads.DplayStreamSelector {
    public static java.lang.Object preferFallbackType(java.lang.Object, java.lang.Object);
}

# HBO Max — Remove Ad Periods. HboManifestFilter.captureStreams / filter are called
# only from injected smali (at PlayableKt.getStreamInfo and
# ExoPlayerDashManifestParser.parse, CreateTimelineUseCase.invoke), so R8 would strip the class.
# Keep all entry points.
-keep class ajstrick81.morphe.extension.hbomax.ads.HboManifestFilter {
    public static void captureStreams(java.lang.Object);
    public static java.io.InputStream filter(java.lang.Object, java.io.InputStream);
    public static java.lang.Object timelineStreamInfo(java.lang.Object);
    public static boolean isActive();
}

# HBO Max — playback-speed control (issue #258, opt-in). Two entry points are
# called from injected smali: HboSpeedController.setContext (at
# BeamApplication.onCreate) and PlayerBridge.onPlayerCreated / setSpeedNative (at
# the media3 ExoPlayer constructor).
#
# The WHOLE package is kept, not just those entry points. HboSpeedPanel extends
# android.widget.Button, and when only the entry points were kept R8 inlined /
# merged / renamed the rest across that View-subclass boundary and emitted
# bytecode the ART verifier rejects at class-load — a startup VerifyError on
# HboSpeedController ("'this' ... not instance of android.widget.Button") the
# first time BeamApplication.onCreate referenced it. Keeping every class and
# member in the package stops R8 from optimizing across these UI classes and
# leaves the bytecode verifiable.
-keep class ajstrick81.morphe.extension.hbomax.speed.** { *; }

# Paramount+ — LIVE sports slate PTS-aligner. MorpheTsRewriter.alignSlateToLive(String,String)
# is called only from injected smali (invoke-static {} in AviaNetworkInterceptor.intercept),
# so R8 sees it as unreferenced and would strip or rename it. Keep the class and the entry point.
-keep class ajstrick81.morphe.extension.paramount.ads.MorpheTsRewriter {
    public static byte[] alignSlateToLive(java.lang.String, java.lang.String);
}

# Prime Video ATV — live commercial-break slate. Called only from injected
# smali: MainActivity.onStart/onStop, MediaPipelineBackendEngine
# init/setProperty/shutdown/destroy, and media3
# MediaCodecVideoRenderer.processOutputBuffer (onFrame).
-keep class ajstrick81.morphe.extension.primevideo.live.PrimeVideoLiveSlateHelper {
    public static void registerActivity(android.app.Activity);
    public static void unregisterActivity(android.app.Activity);
    public static void onEngine(java.lang.Object);
    public static void onEngineGone(java.lang.Object);
    public static java.lang.String filterProperty(java.lang.Object, java.lang.String, java.lang.String);
    public static void onFrame(long);
}

# ESPN Android TV — live passthrough-SSAI slate overlay helper. Called directly
# from injected smali via invoke-static {} in PlayerActivity.onResume()/onPause(),
# MediaPlayerViewModel.attachSession(), sessionListener.onEvent(),
# SgaiPlaybackSession.playlistRetrieved(), and
# MediaPlayerViewModel.createAndEmitProgramData$lambda (onProgramData).
-keep class ajstrick81.morphe.extension.espn.ads.EspnAdBreakOverlayHelper {
    public static void registerActivity(android.app.Activity);
    public static void unregisterActivity(android.app.Activity);
    public static void setSession(java.lang.Object);
    public static void onPlayerEvent(java.lang.Object);
    public static void onDateRanges(java.lang.Object);
    public static void onProgramData(java.lang.Object);
}
# EspnAdBreakOverlayHelper reflects the app's suspend DisneyMediaPlaybackSession
# chain and passes its own kotlin.coroutines.Continuation; keep the coroutine
# framework classes un-renamed in the extension (R8 was renaming Continuation to
# `q`, breaking the reflective call).
-keep class kotlin.coroutines.Continuation { *; }
-keep class kotlin.coroutines.CoroutineContext { *; }
-keep class kotlin.coroutines.EmptyCoroutineContext { *; }
-keep class kotlin.coroutines.jvm.internal.** { *; }

# Tubi — "Block analytics & tracking" (opt-in). openConnection / install /
# blockWebRequest are called only from injected smali via invoke-static, and
# BlockInterceptor is matched by instanceof, so R8 must keep all of them.
-keep class ajstrick81.morphe.extension.tubi.privacy.TrackerBlocker {
    public static *** openConnection(java.net.URL);
    public static void install(okhttp3.OkHttpClient$Builder);
    public static *** blockWebRequest(android.webkit.WebResourceRequest);
}
-keep class ajstrick81.morphe.extension.tubi.privacy.TrackerBlocker$BlockInterceptor { *; }

# ViX — "Skip ads": filter(InputStream) is called only from smali injected into
# media3's DashManifestParser.parse, so R8 must keep it.
-keep class ajstrick81.morphe.extension.vix.ads.AdPeriodFilter {
    public static java.io.InputStream filter(java.io.InputStream);
}

# YouTube TV — GmsCore support (MicroG-RE) availability check.
# checkGmsCore(Object) is called via invoke-static from smali injected into
# CobaltActivity.onCreate (see youtubetv/misc/gms/GmsCoreSupportPatch.kt), so R8
# sees it as unreferenced and would strip or rename it. The parameter stays
# java.lang.Object: the extension is reflection-only and the injected descriptor
# is (Ljava/lang/Object;)V.
-keep class ajstrick81.morphe.extension.youtubetv.gms.GmsCoreSupportPatch {
    public static void checkGmsCore(java.lang.Object);
}

# YouTube TV — "Skip ads" script injection into the Cobalt leanback web app.
# TvScripts.setWebContents / onPageEvent / onTitle are called only from smali
# injected into StartupGuardNavigationObserver (see youtubetv/misc/scripts/
# TvScriptsPatch.kt), so R8 sees them as unreferenced and would strip or rename
# them. TvScriptsPayload needs no rule: its SCRIPT constant is inlined by javac.
-keep class ajstrick81.morphe.extension.youtubetv.scripts.TvScripts {
    public static void setWebContents(java.lang.Object);
    public static void onPageEvent(java.lang.String);
    public static void onTitle(java.lang.String);
}

# Mediaset Infinity Android TV — "Skip ads". MediasetAdBlocker.intercept is called
# only from smali injected at the top of the shell's WebViewClient
# .shouldInterceptRequest (see mediaset/ads/SkipAdsPatch.kt), so R8 would strip it.
-keep class ajstrick81.morphe.extension.mediaset.ads.MediasetAdBlocker {
    public static android.webkit.WebResourceResponse intercept(android.webkit.WebResourceRequest);
}

# Mediaset Infinity España TV — "Skip ads". MediasetSpainAds is called only from smali
# injected into BasePlayerFragment.preparePlayback, AdActivity.initAds,
# TVAdPauseView.showAdOnPause and AdInContentView.showAdInContent
# (see mediasetspain/ads/SkipAdsPatch.kt), so R8 would strip it.
-keep class ajstrick81.morphe.extension.mediasetspain.ads.MediasetSpainAds {
    public static boolean showPrerolls(boolean);
    public static void skippedLaunchAd();
    public static void skippedPauseAd();
    public static void skippedInContentAd();
}

# YouTube TV (com.google.android.youtube.tvunplugged) — "Live ad-break slate".
# SlateController's hooks are called only from smali injected into
# CobaltActivity.onCreate, AudioTrackBridge.write and the activity base class's
# dispatchKeyEvent (see tvunplugged/slate/LiveSlatePatch.kt), so R8 would strip
# them. setBreakActive/isShowing are the entry points for an automatic trigger.
-keep class ajstrick81.morphe.extension.tvunplugged.slate.SlateController {
    public static void onActivityCreate(android.app.Activity);
    public static android.view.KeyEvent onKey(android.app.Activity, android.view.KeyEvent);
    public static void muteBytes(byte[]);
    public static void muteFloats(float[]);
    public static void setBreakActive(boolean);
    public static boolean isShowing();
}
