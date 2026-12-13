package ajstrick81.morphe.patches.tvunplugged.slate

import ajstrick81.morphe.patches.tvunplugged.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch

private const val EXTENSION_CLASS =
    "Lajstrick81/morphe/extension/tvunplugged/slate/SlateController;"
private const val GAME_ACTIVITY = "Lcom/google/androidgamesdk/GameActivity;"
private const val KEY_EVENT = "Landroid/view/KeyEvent;"

/** Folder in the APK the extension reads (see SlateController.ASSET_DIR). */
private const val ASSET_DIR = "assets/morphe_slates"

/** Folder on the patch classpath: patches/src/main/resources/tvunplugged/slates/. */
private const val RESOURCE_DIR = "/tvunplugged/slates"

/**
 * One selectable slate scene. [files] are the clip names in [RESOURCE_DIR]; they keep
 * the same names in the APK. The number prefix sets the scene order.
 */
private class SlateScene(
    val key: String,
    val title: String,
    val description: String,
    val files: List<String>,
)

private val SCENES = listOf(
    SlateScene(
        "slatePool", "Pool", "Sunlit pool water (AW-03).",
        listOf("10_pool.mp4"),
    ),
    SlateScene(
        "slateBeach", "Beach", "Tropical beach with palms (AW-04).",
        listOf("20_beach.mp4"),
    ),
    SlateScene(
        "slateStream", "Stream", "Stream running through a forest (AW-05).",
        listOf("30_stream.mp4"),
    ),
    SlateScene(
        "slateRainforest", "Rainforest", "Misty rainforest pond (AW-06).",
        listOf("40_rainforest.mp4"),
    ),
    SlateScene(
        "slateSunrise", "Sunrise",
        "Sunrise that plays once, then holds on the risen sun with moving clouds (AW-02).",
        listOf("50_sunrise.intro.mp4", "50_sunrise.hold.mp4"),
    ),
)

// Hooks the app; unnamed, so it only runs as a dependency of the slate patch below.
private val liveSlateHooksPatch = bytecodePatch {
    compatibleWith(Constants.COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        // 1) Attach the slate overlay once Cobalt's activity is created. /range forms
        //    throughout: in big methods the p-registers sit above v15.
        CobaltActivityOnCreateFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p0 .. p0 }, $EXTENSION_CLASS->onActivityCreate(Landroid/app/Activity;)V",
        )

        // 2) Mute the channel while the slate is up: zero-fill both PCM write paths.
        AudioTrackBridgeWriteBytesFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p1 .. p1 }, $EXTENSION_CLASS->muteBytes([B)V",
        )
        AudioTrackBridgeWriteFloatsFingerprint.methodOrNull?.addInstructions(
            0,
            "invoke-static/range { p1 .. p1 }, $EXTENSION_CLASS->muteFloats([F)V",
        )

        // 3) Remote keys. GameActivity extends androidx's activity base class, whose
        //    final dispatchKeyEvent sits at the top of the key chain (`Len;` on 3.83.01).
        //    It's R8-renamed, so find it from GameActivity's superclass instead of its
        //    name. The method may have no spare registers, so the extension returns the
        //    event (pass through) or null (consumed) into p1, which needs none: `this`
        //    (p0) is never touched on the pass-through path.
        val baseType = mutableClassDefByOrNull { it.type == GAME_ACTIVITY }?.superclass
            ?: throw PatchException("$GAME_ACTIVITY not found")
        val dispatchKey = mutableClassDefByOrNull { it.type == baseType }
            ?.methods
            ?.firstOrNull { method ->
                method.name == "dispatchKeyEvent" &&
                    method.returnType == "Z" &&
                    method.parameterTypes.map { it.toString() } == listOf(KEY_EVENT) &&
                    method.implementation != null
            }
            ?: throw PatchException("dispatchKeyEvent not found in $baseType")

        dispatchKey.addInstructionsWithLabels(
            0,
            """
                invoke-static/range { p0 .. p1 }, $EXTENSION_CLASS->onKey(Landroid/app/Activity;$KEY_EVENT)$KEY_EVENT
                move-result-object p1
                if-nez p1, :morphe_yttv_slate_pass
                const/4 p0, 0x1
                return p0
                :morphe_yttv_slate_pass
                nop
            """,
        )

    }
}

@Suppress("unused")
val liveSlatePatch = resourcePatch(
    name = "Live ad-break slate",
    description = "Covers YouTube TV's live commercial breaks with a full-screen, looping " +
        "\"we'll be right back\" slate and mutes the channel while it's up. The ads still play " +
        "underneath (YouTube TV stitches them into the live stream on its servers, so they can't " +
        "be removed); the slate only hides them, and the stream stays at the live edge. Hold OK " +
        "for one second to show or hide it. While it's up, press OK (or Up/Down) for scene " +
        "tiles to pick from, Left/Right to switch scenes directly, and Back to hide it; your " +
        "scene is remembered. With the slate down, a short OK press works as normal. The clips are YouTube TV's own house-ad " +
        "loops, cleaned up and upscaled to 4K, and are bundled in the app: nothing is downloaded. " +
        "Each scene adds 10-21 MB to the app; untick the ones you don't want.",
    default = false,
) {
    compatibleWith(Constants.COMPATIBILITY)
    dependsOn(liveSlateHooksPatch)

    val chosen = SCENES.associateWith { scene ->
        booleanOption(
            key = scene.key,
            default = true,
            title = "Scene: ${scene.title}",
            description = "${scene.description} Bundle this scene in the app.",
            required = true,
        )
    }

    execute {
        val selected = SCENES.filter { chosen.getValue(it).value == true }
        if (selected.isEmpty()) {
            throw PatchException("Live ad-break slate: pick at least one scene.")
        }
        selected.flatMap { it.files }.forEach { name ->
            val bytes = object {}.javaClass.getResourceAsStream("$RESOURCE_DIR/$name")
                ?.use { it.readBytes() }
                ?: throw PatchException("Live ad-break slate: $RESOURCE_DIR/$name is missing from the patch bundle")
            get("$ASSET_DIR/$name").apply {
                parentFile?.mkdirs()
                writeBytes(bytes)
            }
        }
    }
}
