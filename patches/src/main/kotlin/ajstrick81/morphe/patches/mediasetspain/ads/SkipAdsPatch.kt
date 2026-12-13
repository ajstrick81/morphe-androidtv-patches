package ajstrick81.morphe.patches.mediasetspain.ads

import ajstrick81.morphe.patches.mediasetspain.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

private const val EXTENSION =
    "Lajstrick81/morphe/extension/mediasetspain/ads/MediasetSpainAds;"

@Suppress("unused")
val mediasetSpainSkipAdsPatch = bytecodePatch(
    name = "Skip ads",
    description = "Turns off the Google IMA pre-roll and mid-roll ads in Mediaset Infinity " +
        "España TV on demand and before live channels, skips the ad shown at launch, and " +
        "hides the pause-screen and in-video banner ads. Live channels that use Google DAI " +
        "(ads stitched into the stream on the server) and the channels' own broadcast ad " +
        "breaks are not affected.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    extendWith("extensions/extension.mpe")

    execute {
        // Hook 1: showPrerolls -> false, so no IMA request (no pre-roll, no mid-rolls).
        // p2 is the boolean parameter; the extension logs and returns false.
        PreparePlaybackFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {p2}, $EXTENSION->showPrerolls(Z)Z
                move-result p2
            """,
        )

        // Hook 2: launch ad -> straight to the home screen (the onAdsError path).
        AdActivityInitAdsFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {}, $EXTENSION->skippedLaunchAd()V
                invoke-direct {p0}, Les/mediaset/apptv/ui/ad/AdActivity;->goToMainActivity()V
                return-void
            """,
        )

        // Hooks 3 and 4: pause-screen and in-content banner ads stay hidden.
        TvShowAdOnPauseFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {}, $EXTENSION->skippedPauseAd()V
                return-void
            """,
        )
        TvShowAdInContentFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static {}, $EXTENSION->skippedInContentAd()V
                return-void
            """,
        )
    }
}
