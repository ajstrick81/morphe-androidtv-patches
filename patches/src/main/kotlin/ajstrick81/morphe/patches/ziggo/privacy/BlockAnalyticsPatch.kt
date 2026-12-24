package ajstrick81.morphe.patches.ziggo.privacy

import ajstrick81.morphe.patches.ziggo.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.smali.ExternalLabel
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import org.w3c.dom.Element

// ─────────────────────────────────────────────────────────────────────────────
// Block analytics & tracking (OPT-IN, default OFF).
//
//   1. Manifest: Google's documented switches turn off Firebase Analytics and
//      Performance for good, and the advertising-ID permissions are removed.
//   2. Conviva: the Flutter channel that drives it is answered but ignored, so the
//      SDK never gets its key, viewer ID, stream URL or DRM level.
//   3. Adobe: never receives its app ID, so it has nowhere to send events.
//   4. Crashlytics: the app's own on/off call is forced to "off".
//
// Not touched: sign-in, DRM, entitlement and network checks, the concurrent-stream
// limit, the NAGRA watermark, Firebase Messaging and Remote Config. Ziggo's own
// first-party analytics run in Dart and are NOT blocked.
// ─────────────────────────────────────────────────────────────────────────────

private const val LOG_TAG = "ZiggoPatch"

private val manifestSwitches = mapOf(
    "firebase_analytics_collection_deactivated" to "true",
    "firebase_performance_collection_deactivated" to "true",
    "firebase_crashlytics_collection_enabled" to "false",
    "google_analytics_adid_collection_enabled" to "false",
    "google_analytics_ssaid_collection_enabled" to "false",
    "google_analytics_default_allow_ad_personalization_signals" to "false",
)

private val advertisingIdPermissions = setOf(
    "com.google.android.gms.permission.AD_ID",
    "android.permission.ACCESS_ADSERVICES_AD_ID",
    "android.permission.ACCESS_ADSERVICES_ATTRIBUTION",
)

private val analyticsManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as Element

            val existing = mutableMapOf<String, Element>()
            val metaData = application.getElementsByTagName("meta-data")
            for (i in 0 until metaData.length) {
                val element = metaData.item(i) as? Element ?: continue
                existing[element.getAttribute("android:name")] = element
            }
            for ((name, value) in manifestSwitches) {
                val element = existing[name] ?: document.createElement("meta-data").also {
                    it.setAttribute("android:name", name)
                    application.appendChild(it)
                }
                element.setAttribute("android:value", value)
            }

            // Collect first: the NodeList is live and shrinks while removing.
            val permissions = document.getElementsByTagName("uses-permission")
            (0 until permissions.length)
                .mapNotNull { permissions.item(it) as? Element }
                .filter { it.getAttribute("android:name") in advertisingIdPermissions }
                .forEach { it.parentNode.removeChild(it) }
        }
    }
}

@Suppress("unused")
val blockAnalyticsPatch = bytecodePatch(
    name = "Block analytics & tracking",
    description = "Turns off third-party tracking in Ziggo GO TV: Conviva, Adobe, Firebase " +
        "Analytics, Performance and Crashlytics, and the advertising ID. Ziggo's own analytics " +
        "are not blocked. Sign-in, DRM and network checks are left alone. " +
        "Opt-in / experimental: not yet tested on a TV.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)

    dependsOn(analyticsManifestPatch)

    execute {
        // Conviva. R8 renames the Flutter types, so read them off the method itself:
        // parameter 0 is MethodCall (its first String field is the method name),
        // parameter 1 is MethodChannel.Result. Parameters sit above v15 here, so they
        // are moved down before use.
        ConvivaChannelFingerprint.method.let { method ->
            val (callType, resultType) = method.parameterTypes.map { it.toString() }
            val nameField = method.implementation!!.instructions
                .filter { it.opcode == Opcode.IGET_OBJECT }
                .map { (it as ReferenceInstruction).reference as FieldReference }
                .firstOrNull { it.definingClass == callType && it.type == "Ljava/lang/String;" }
                ?: throw PatchException("Ziggo GO TV: Conviva channel method-name field not found")

            method.addInstructionsWithLabels(
                0,
                """
                    move-object/from16 v0, p1
                    iget-object v0, v0, $callType->${nameField.name}:Ljava/lang/String;
                    const-string v1, "getConvivaVersion"
                    invoke-virtual { v1, v0 }, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                    move-result v0
                    if-nez v0, :original
                    const-string v0, "$LOG_TAG"
                    const-string v1, "Conviva call ignored"
                    invoke-static { v0, v1 }, Landroid/util/Log;->i(Ljava/lang/String;Ljava/lang/String;)I
                    move-object/from16 v0, p2
                    const-string v1, ""
                    invoke-interface { v0, v1 }, $resultType->success(Ljava/lang/Object;)V
                    return-void
                """,
                ExternalLabel("original", method.getInstruction(0)),
            )
        }

        // Adobe. The same lambda class also serves a second, do-nothing case that
        // returns null, so an early null is valid for both.
        AdobeConfigureFingerprint.method.addInstructions(
            0,
            """
                const-string v0, "$LOG_TAG"
                const-string v1, "Adobe app ID withheld"
                invoke-static { v0, v1 }, Landroid/util/Log;->i(Ljava/lang/String;Ljava/lang/String;)I
                const/4 v0, 0x0
                return-object v0
            """,
        )

        // Crashlytics. Replace the Boolean argument with FALSE right before the call.
        CrashlyticsToggleFingerprint.method.let { method ->
            val instructions = method.implementation!!.instructions.toList()
            val index = instructions.indexOfFirst { it.isBooleanSetterCall() }
            val argument = (instructions[index] as FiveRegisterInstruction).registerD
            method.addInstructions(
                index,
                "sget-object v$argument, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;",
            )
        }
    }
}
