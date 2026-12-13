package ajstrick81.morphe.patches.mediasetspain.ads

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Mediaset Infinity España TV (tv.accedo.mitele_xdk) — ad seams.
//
// Recon of 2.15.1 (versionCode 597, #390). Despite the "accedo xdk" package name
// this is a native leanback app, not a WebView shell. The app code
// (es.mediaset.apptv) plays through Mediaset's own player SDK
// (com.mediaset.player_sdk_android, ExoPlayer 2) and its ad module
// (com.mediaset.videoads). Neither is obfuscated, so every hook pins a real name.
//
//   • VOD + live pre-roll and VOD mid-rolls: client-side Google IMA. The player
//     makes ONE IMA request, in BasePlayerFragment.onPlayerServiceBound, only when
//     showPrerolls is true. Mid-rolls (PlayerVodFragment.playMidroll) start that
//     same AdsManager, so with no request there are no mid-rolls either.
//   • Live DAI (PlayerLiveFragment.playDaiContent): ads stitched into the stream
//     on the server. Not touched.
//   • Launch ad: SplashActivity always routes through AdActivity, which plays an
//     IMA ad (VideoAdsComponent) and then opens the home screen.
//   • Pause ad (TVAdPauseView) and in-content "L" banner (AdInContentView): image
//     ads drawn over the player.
// ─────────────────────────────────────────────────────────────────────────────

// Hook 1: BasePlayerFragment.preparePlayback(String adTag, boolean showPrerolls).
//
// The only place adTag/showPrerolls are stored; VOD (onVideoDelivered), live
// (onPlaybackAllowedByOffersAndParentalControl) and offline playback all call it.
// With showPrerolls false, onPlayerServiceBound takes the app's own no-ads branch:
// hideAdPlayer(), then onPlayerDidSetup() after 2 s, the path subscribers get. The
// adTag is kept, because the true-but-null-tag branch does nothing at all (a stall).
object PreparePlaybackFingerprint : Fingerprint(
    definingClass = "Lcom/mediaset/player_sdk_android/ui/fragments/BasePlayerFragment;",
    name = "preparePlayback",
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Z"),
)

// Hook 2: AdActivity.initAds(String adTag).
//
// Called once the launch ad's tag has loaded; it hands the tag to VideoAdsComponent.
// Calling the activity's own goToMainActivity() instead is exactly what onAdsError()
// does, so launch carries on to ScreenHostActivity with the intent's deep link,
// action and Fire TV autoplay extra intact.
object AdActivityInitAdsFingerprint : Fingerprint(
    definingClass = "Les/mediaset/apptv/ui/ad/AdActivity;",
    name = "initAds",
    returnType = "V",
    parameters = listOf("Ljava/lang/String;"),
)

// Hook 3: TVAdPauseView.showAdOnPause(AdDataResponse).
//
// Loads the pause-ad image and makes the view visible. Display only: nothing
// waits on it, and the view simply stays hidden.
object TvShowAdOnPauseFingerprint : Fingerprint(
    definingClass = "Lcom/mediaset/videoads/components/ui/TVAdPauseView;",
    name = "showAdOnPause",
    returnType = "V",
    parameters = listOf("Lcom/mediaset/videoads/provider/entities/AdDataResponse;"),
)

// Hook 4: AdInContentView.showAdInContent(AdDataResponse).
//
// The TV in-content banner: loads the image, makes the view visible and sets a
// click listener. Display only, like hook 3.
object TvShowAdInContentFingerprint : Fingerprint(
    definingClass = "Lcom/mediaset/videoads/components/ui/AdInContentView;",
    name = "showAdInContent",
    returnType = "V",
    parameters = listOf("Lcom/mediaset/videoads/provider/entities/AdDataResponse;"),
)
