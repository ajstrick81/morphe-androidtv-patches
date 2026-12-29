package ajstrick81.morphe.patches.channel4.ads

import ajstrick81.morphe.patches.channel4.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val AD_BLOCKER = "Lajstrick81/morphe/extension/channel4/ads/Channel4AdBlocker;"
private const val WEB_VIEW = "Landroid/webkit/WebView;"
private const val REQUEST = "Landroid/webkit/WebResourceRequest;"
private const val RESPONSE = "Landroid/webkit/WebResourceResponse;"

@Suppress("unused")
val channel4SkipAdsPatch = bytecodePatch(
    name = "Skip ads",
    description = "Tells Channel 4's web player there are no ads to show, so on-demand " +
        "programmes play without pre-roll, mid-roll or pause ads, and sponsor badges in the " +
        "menus stay blank. Live channels are not affected: their ad breaks are part of the " +
        "stream.",
) {
    compatibleWith(Constants.COMPATIBILITY)

    extendWith("extensions/extension.mpe")

    execute {
        // Hook 1. This is the patch's only hook, so a miss is fatal on purpose: carrying on
        // would hand the user an app that says it is patched and still plays every ad.
        val client = WebViewClientFingerprint.classDefOrNull
            ?: throw PatchException("The app's WebViewClient was not found")

        // 1.0.3 has no override. If a later build adds one, a second copy would be an
        // invalid class, so stop with a clear message instead.
        if (client.methods.any { it.name == "shouldInterceptRequest" }) {
            throw PatchException("${client.type} already overrides shouldInterceptRequest")
        }

        // Add: WebResourceResponse shouldInterceptRequest(WebView, WebResourceRequest).
        // Null means "load it normally", which is also what the default WebViewClient
        // returns, so every request that isn't an ad request behaves as before.
        val interceptMethod = MutableMethod(
            ImmutableMethod(
                client.type,
                "shouldInterceptRequest",
                listOf(WEB_VIEW, REQUEST).map { ImmutableMethodParameter(it, null, null) },
                RESPONSE,
                AccessFlags.PUBLIC.value,
                null,
                null,
                // v0, this, and the two parameters.
                MutableMethodImplementation(4),
            ),
        )
        interceptMethod.addInstructions(
            0,
            """
                invoke-static { p2 }, $AD_BLOCKER->intercept($REQUEST)$RESPONSE
                move-result-object v0
                return-object v0
            """,
        )
        client.methods.add(interceptMethod)
    }
}
