package ajstrick81.morphe.patches.ziggo.layout

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import org.w3c.dom.Element

// ─────────────────────────────────────────────────────────────────────────────
// Fit the Ziggo GO *phone* app (com.lgi.ziggotv) to a TV screen. Layout only.
//
// The app picks its layout from the screen's shortest side in dp: under 600 is a
// phone, and phone mode is locked to portrait. A 1080p TV at the usual 320 dpi
// measures 540 dp, so it gets an upright phone layout on a landscape screen.
//
//   1. `is_tablet_mode` is the app's own switch (true from sw600dp). Turned on.
//   2. The activity gets a density that makes the shortest side 720 dp (240 dpi on
//      1080p, 480 on 4K). FlutterView and Flutter's platform views both read it
//      from the activity, so the UI and the video surface stay in step.
//
// Step 2 applies only on Android TV or a device with no touchscreen, and only ever
// makes things smaller. It affects this app, not the rest of the TV.
//
// Not touched: sign-in, DRM, network, region and stream-limit checks, and what the
// app reports as its OS. It does not add remote-control navigation.
// ─────────────────────────────────────────────────────────────────────────────

private const val TARGET_SHORT_SIDE_DP = 720

// 5.31.15512 (versionCode 100033051), 2026-12-24. Static analysis only: NOT run on
// any device yet.
private val PHONE_APP_COMPATIBILITY = Compatibility(
    name = "Ziggo GO (phone app)",
    packageName = "com.lgi.ziggotv",
    formFactor = FormFactor.MOBILE,
    appIconColor = 0xFF6000,
    targets = listOf(AppTarget("5.31.15512", isExperimental = true)),
)

private object MainActivityOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/libertyglobal/horizonx/MainActivity;",
    name = "onCreate",
    returnType = "V",
)

private val tabletModePatch = resourcePatch {
    execute {
        document("res/values/bools.xml").use { document ->
            val bools = document.getElementsByTagName("bool")
            val tabletMode = (0 until bools.length)
                .mapNotNull { bools.item(it) as? Element }
                .singleOrNull { it.getAttribute("name") == "is_tablet_mode" }
                ?: throw PatchException("Ziggo GO: is_tablet_mode not found")
            tabletMode.textContent = "true"
        }
    }
}

@Suppress("unused")
val fitPhoneAppToTvPatch = bytecodePatch(
    name = "Fit phone app to TV",
    description = "Makes the Ziggo GO phone app use its landscape tablet layout at a sensible " +
        "size when it runs on a TV. Layout only: it doesn't add remote-control navigation or " +
        "change where the app works. Experimental: not yet tested on a TV.",
) {
    compatibleWith(PHONE_APP_COMPATIBILITY)

    dependsOn(tabletModePatch)

    execute {
        val activity = MainActivityOnCreateFingerprint.classDef
        if (activity.methods.any { it.name == "attachBaseContext" }) {
            throw PatchException("Ziggo GO: MainActivity already overrides attachBaseContext")
        }

        val method = MutableMethod(
            ImmutableMethod(
                activity.type,
                "attachBaseContext",
                listOf(ImmutableMethodParameter("Landroid/content/Context;", null, null)),
                "V",
                AccessFlags.PROTECTED.value,
                null,
                null,
                // Four locals, then `this` and the context.
                MutableMethodImplementation(4 + 2),
            ),
        )
        method.addInstructions(
            0,
            """
                invoke-virtual { p1 }, Landroid/content/Context;->getPackageManager()Landroid/content/pm/PackageManager;
                move-result-object v0
                const-string v1, "android.software.leanback"
                invoke-virtual { v0, v1 }, Landroid/content/pm/PackageManager;->hasSystemFeature(Ljava/lang/String;)Z
                move-result v1
                if-nez v1, :tv
                const-string v1, "android.hardware.touchscreen"
                invoke-virtual { v0, v1 }, Landroid/content/pm/PackageManager;->hasSystemFeature(Ljava/lang/String;)Z
                move-result v1
                if-nez v1, :attach

                :tv
                invoke-virtual { p1 }, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
                move-result-object v0
                invoke-virtual { v0 }, Landroid/content/res/Resources;->getDisplayMetrics()Landroid/util/DisplayMetrics;
                move-result-object v0
                iget v1, v0, Landroid/util/DisplayMetrics;->widthPixels:I
                iget v2, v0, Landroid/util/DisplayMetrics;->heightPixels:I
                invoke-static { v1, v2 }, Ljava/lang/Math;->min(II)I
                move-result v1
                mul-int/lit16 v1, v1, 160
                div-int/lit16 v1, v1, $TARGET_SHORT_SIDE_DP
                iget v2, v0, Landroid/util/DisplayMetrics;->densityDpi:I
                if-lez v1, :attach
                if-ge v1, v2, :attach

                new-instance v2, Landroid/content/res/Configuration;
                invoke-direct { v2 }, Landroid/content/res/Configuration;-><init>()V
                iput v1, v2, Landroid/content/res/Configuration;->densityDpi:I
                const/16 v3, $TARGET_SHORT_SIDE_DP
                iput v3, v2, Landroid/content/res/Configuration;->smallestScreenWidthDp:I
                invoke-virtual { p1, v2 }, Landroid/content/Context;->createConfigurationContext(Landroid/content/res/Configuration;)Landroid/content/Context;
                move-result-object p1
                const-string v0, "ZiggoPatch"
                invoke-static { v1 }, Ljava/lang/String;->valueOf(I)Ljava/lang/String;
                move-result-object v1
                const-string v2, "TV layout, density "
                invoke-virtual { v2, v1 }, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                invoke-static { v0, v1 }, Landroid/util/Log;->i(Ljava/lang/String;Ljava/lang/String;)I

                :attach
                invoke-super { p0, p1 }, ${activity.superclass}->attachBaseContext(Landroid/content/Context;)V
                return-void
            """,
        )
        activity.methods.add(method)
    }
}
