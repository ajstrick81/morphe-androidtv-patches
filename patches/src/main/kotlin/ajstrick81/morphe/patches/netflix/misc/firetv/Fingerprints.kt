package ajstrick81.morphe.patches.netflix.misc.firetv

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

// ─────────────────────────────────────────────────────────────────────────────
// The method that answers Fire TV's capability request (#420).
//
// When the Fire TV launcher sends com.amazon.device.REQUEST_CAPABILITIES,
// CapabilityRequestReceiver.onReceive calls this static (Context, Z, Z)V
// helper. It broadcasts com.amazon.device.CAPABILITIES to com.amazon.tv.launcher
// with the app's launch target: PLAY_INTENT_PACKAGE (signed in) or
// SIGNIN_INTENT_PACKAGE, plus the class com.netflix.ninja.MainActivity, the
// amzn_deeplink_data extra name and partner ID GVCPO. Both package extras come
// from one hardcoded const-string "com.netflix.ninja", which the clone keeps.
//
// The method name rotates per build (25028: M135Cu0D; 27249: M0s8NeYn;
// 29005: INotificationSideChannelDefault), so we anchor on the extra key. It
// matched exactly one method in 13.0.1 25028, 13.2.2 27249 and 13.2.5 29005
// (static check, 2026-12-22), each with exactly one "com.netflix.ninja" literal.
// ─────────────────────────────────────────────────────────────────────────────
internal object FireTvCapabilitiesFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("Landroid/content/Context;", "Z", "Z"),
    filters = listOf(string("amazon.intent.extra.PLAY_INTENT_PACKAGE")),
)
