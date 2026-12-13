package ajstrick81.morphe.patches.mediasetspain.ads

import ajstrick81.morphe.patches.mediasetspain.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private const val EXTENSION =
    "Lajstrick81/morphe/extension/mediasetspain/ads/MediasetSpainAds;"

@Suppress("unused")
val mediasetSpainSkipAdsPatch = bytecodePatch(
    name = "Skip ads",
    description = "Turns off the Google IMA ads Mediaset Infinity España plays before and " +
        "during on-demand videos and before live channels, and skips the app-open ad and " +
        "page interstitials. Live channels that use Google DAI (ads stitched into the " +
        "stream on the server) are not affected.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    extendWith("extensions/extension.mpe")

    execute {
        // Hook 1: AdProviderConfig.enabled() -> FALSE (logged by the extension).
        // .locals 1 on 7.0.21, so v0 is free.
        AdProviderEnabledFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {}, $EXTENSION->adProviderEnabled()Ljava/lang/Boolean;
                move-result-object v0
                return-object v0
            """,
        )

        // Hook 2: showOpenAppAdCallFragment returns Unit without showing the ad.
        // .locals 8 on 7.0.21.
        ShowOpenAppAdFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {}, $EXTENSION->skippedOpenAppAd()V
                sget-object v0, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
                return-object v0
            """,
        )

        // Hook 3: showInterstitialAd(IPage) returns before posting the ad event.
        ShowInterstitialAdFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {}, $EXTENSION->skippedInterstitial()V
                return-void
            """,
        )
    }
}
