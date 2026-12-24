package ajstrick81.morphe.patches.ziggo.ads

import ajstrick81.morphe.patches.ziggo.shared.Constants
import app.morphe.patcher.patch.resourcePatch

@Suppress("unused")
val removePauseAdsPatch = resourcePatch(
    name = "Remove pause ads",
    description = "Stops Ziggo GO TV from showing an ad when you pause. The app's own pause-ad " +
        "check always answers \"no\". Experimental: not yet tested on a TV.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    execute {
        applyNativeEdits("pause-ad", PAUSE_AD_EDITS)
    }
}

@Suppress("unused")
val removeFastForwardAdsPatch = resourcePatch(
    name = "Remove fast-forward ads",
    description = "Stops Ziggo GO TV from playing an ad when you fast-forward in replay TV or " +
        "recordings. Ads that are part of the broadcast or stream still play, and Ziggo's own " +
        "limits on skipping are unchanged. Experimental: not yet tested on a TV.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    execute {
        applyNativeEdits("fast-forward-ad", FAST_FORWARD_AD_EDITS)
    }
}
