package ajstrick81.morphe.patches.mediasetspain.ads

import app.morphe.patcher.Fingerprint

// ─────────────────────────────────────────────────────────────────────────────
// Mediaset Infinity España (com.mitelelite, formerly Mitele) — ad seams.
//
// Recon of 7.0.21 (#390), the build APKMirror lists with the leanback capability
// (minSdk 24). Newer 7.2.x builds need Android 12L and don't declare TV support,
// so they aren't targeted.
//
// Unlike the Italian Mediaset Infinity TV app (a WebView shell, see ../mediaset),
// this is a native Kotlin app. Playback goes through Mediaset's own player kit
// (it.mediaset.lab.player.kit, the RTI Lab player) on media3, with ads from the
// Google IMA SDK:
//   • VOD / restart / live pre-roll: client-side IMA VAST. The kit reads a
//     GoogleIMA config (an AdProviderConfig) from the remote player config and
//     only starts the ad flow when its enabled() flag is true.
//   • Live DAI: when daiEnabled() is set and the channel has a DAI asset key,
//     the kit builds an IMA DAI stream. Not touched here (see SkipAdsPatch).
//   • App-open ad: OpenAppAdCallHelper shows a full-screen IMA ad at launch.
//   • Interstitials: page view models post a Google Ad Manager interstitial.
//
// The player-kit config classes and the open-app helper keep their real names
// (they are (de)serialized config / Koin-injected), so the fingerprints pin
// those names. The rest of the app is heavily R8-renamed and is avoided.
// ─────────────────────────────────────────────────────────────────────────────

// Hook 1: AdProviderConfig.enabled() on 7.0.21.
//
// The master switch for the client IMA ad flow. Two readers on 7.0.21:
//   • PlayerView's play path (static a(PlayerView, internal.d)): ads run only when
//     the GoogleIMA config exists, enabled() is true and the kit's own skip-ads
//     check (skipAdsVod/Restart/Live) is false. Otherwise it goes straight to the
//     content, the same path a disabled config takes.
//   • The IMA ad controller's constructor (player.kit.x): enabled() false leaves
//     its "ads on" field false, so it never requests a tag.
// Returning FALSE takes the app's own "ads disabled" branch, so it is content-safe.
// GoogleIMA is the only subclass; the getter is defined once, on the base class.
object AdProviderEnabledFingerprint : Fingerprint(
    definingClass = "Lit/mediaset/lab/player/kit/config/AdProviderConfig;",
    name = "enabled",
    returnType = "Ljava/lang/Boolean;",
    parameters = listOf(),
)

// Hook 2: OpenAppAdCallHelper.showOpenAppAdCallFragment(FragmentActivity, Continuation)
// on 7.0.21.
//
// The suspend function that shows the app-open (welcome) ad. Its own "nothing to
// show" branch (open-app status flag false) just unlocks its mutex and returns
// Unit; returning Unit at the top is that same outcome, so launch continues normally.
object ShowOpenAppAdFingerprint : Fingerprint(
    definingClass = "Lcom/mediaset/mediasetplay/ui/openapp/OpenAppAdCallHelper;",
    name = "showOpenAppAdCallFragment",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Landroidx/fragment/app/FragmentActivity;", "Lkotlin/coroutines/Continuation;"),
)

// Hook 3: showInterstitialAd(IPage) on the base page view model (cv/h on 7.0.21).
//
// Posts an "interstitial" event carrying the page's AdvContext to the app's event
// manager, which shows a Google Ad Manager interstitial. Pure fire-and-forget (no
// return value, nothing waits on it), so return-void is content-safe. The class
// is R8-renamed, so it's pinned by the kept method name plus the unobfuscated
// IPage parameter type.
object ShowInterstitialAdFingerprint : Fingerprint(
    name = "showInterstitialAd",
    returnType = "V",
    parameters = listOf("Lit/mediaset/rtiuikitcore/model/graphql/IPage;"),
)
