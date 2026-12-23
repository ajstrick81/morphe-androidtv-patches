package ajstrick81.morphe.patches.espn

import app.morphe.patcher.StringComparisonType
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

// ─────────────────────────────────────────────────────────────────────────────
// Names of the Disney player SDK (DMP) classes on builds where R8 minifies them.
//
// Up to 6.11.1 the whole com.disney.dmp.* package kept its real names, and both
// the VOD patch and the slate helper relied on that. In 6.14.0 those classes are
// minified (InterstitialManager is `td6`, TimelineInfo is `mxd`, ...), and such
// names change on every release, so nothing here is pinned to one of them.
//
// Kotlin data classes still print their original property names in toString(),
// e.g. "TimelineInfo(type=" / ", playheadPosition=". That text is the anchor:
// find the class by its label, then take the field the label describes. Every
// lookup checks the field type and throws if the shape moved, because the slate
// helper reads these by reflection and a wrong name would fail silently on-device.
// ─────────────────────────────────────────────────────────────────────────────

private val Instruction.fieldRef get() = (this as? ReferenceInstruction)?.reference as? FieldReference
private val Instruction.methodRef get() = (this as? ReferenceInstruction)?.reference as? MethodReference
private val Instruction.typeRef get() = (this as? ReferenceInstruction)?.reference as? TypeReference
private val Instruction.stringRef get() = ((this as? ReferenceInstruction)?.reference as? StringReference)?.string

private val Method.code get() = implementation?.instructions?.toList().orEmpty()

private val INSTANCE_GETS = setOf(Opcode.IGET, Opcode.IGET_WIDE, Opcode.IGET_OBJECT, Opcode.IGET_BOOLEAN)

/** "Lfoo/Bar;" -> "foo.Bar", the form Class.getName() returns. */
private fun String.toJavaName() = removePrefix("L").removeSuffix(";").replace('/', '.')

private fun ClassDef.toStringCode() =
    methods.firstOrNull { it.name == "toString" && it.parameterTypes.isEmpty() }?.code.orEmpty()

/** The one class whose toString() contains every one of [labels]. */
private fun BytecodePatchContext.classByToString(vararg labels: String): ClassDef {
    val hits = classDefByStrings(labels.first(), StringComparisonType.EQUALS).filter { classDef ->
        // com.espn.eventedge has its own unrelated BreakInfo with the same labels.
        if (classDef.type.startsWith("Lcom/espn/")) return@filter false
        val strings = classDef.toStringCode().mapNotNull { it.stringRef }
        labels.all { it in strings }
    }
    return hits.singleOrNull()
        ?: throw PatchException("ESPN: expected one class printing \"${labels.first()}\", found ${hits.map { it.type }}")
}

/**
 * The manifest tag type, DateRange(id=, map=). The app carries a second class that prints
 * the same text (from the bamtech player library), so take the one the ad listener casts
 * to in the playlistRetrieved() that handles com.disney.media.break.v1.
 */
private fun BytecodePatchContext.manifestDateRangeClass(): ClassDef {
    val casts = classDefByStrings("com.disney.media.break.v1", StringComparisonType.EQUALS)
        .flatMap { it.methods }
        .filter { it.name == "playlistRetrieved" }
        .flatMap { method -> method.code.filter { it.opcode == Opcode.CHECK_CAST }.mapNotNull { it.typeRef?.type } }
        .distinct()
        .mapNotNull { classDefByOrNull(it) }
        .filter { classDef ->
            val strings = classDef.toStringCode().mapNotNull { it.stringRef }
            "DateRange(id=" in strings && ", map=" in strings
        }
    return casts.singleOrNull()
        ?: throw PatchException("ESPN: expected one manifest DateRange type, found ${casts.map { it.type }}")
}

/** The field printed after [label] in this class's toString(), checked against [type]. */
private fun ClassDef.fieldForLabel(label: String, type: String? = null): FieldReference {
    val code = toStringCode()
    val at = code.indexOfFirst { it.stringRef == label }
    val field = code.drop(at + 1).firstOrNull { it.opcode in INSTANCE_GETS }?.fieldRef
    if (at < 0 || field == null || field.definingClass != this.type || (type != null && field.type != type)) {
        throw PatchException("ESPN: could not read the field for \"$label\" in ${this.type} (got $field)")
    }
    return field
}

/**
 * InterstitialManager.isAdDisabled. The class logs its flags on creation
 * (`... isAdDisabled:<z> isISCPEnabled<z>`); take the boolean appended right after
 * the label and follow its register back to the field it was read from.
 */
internal fun BytecodePatchContext.minifiedIsAdDisabledField(): FieldReference {
    val label = " isAdDisabled:"
    val fields = classDefByStrings(label, StringComparisonType.EQUALS).flatMap { it.methods }.mapNotNull { method ->
        val code = method.code
        val at = code.indexOfFirst { it.stringRef == label }
        if (at < 0) return@mapNotNull null
        val append = code.drop(at + 1).firstOrNull {
            it.methodRef?.name == "append" && it.methodRef?.parameterTypes?.singleOrNull()?.toString() == "Z"
        } as? FiveRegisterInstruction ?: return@mapNotNull null
        code.take(at).lastOrNull {
            it.opcode == Opcode.IGET_BOOLEAN && (it as OneRegisterInstruction).registerA == append.registerD
        }?.fieldRef
    }
    return fields.singleOrNull()
        ?: throw PatchException("ESPN: expected one isAdDisabled field from its log line, found $fields")
}

/**
 * The names EspnAdBreakOverlayHelper needs, as "key=value;..." for its
 * configureNames(). Returns null when the DMP SDK kept its real names.
 */
internal fun BytecodePatchContext.minifiedPlayerNames(): String? {
    if (classDefByOrNull("Lcom/disney/dmp/TimelineInfo;") != null) return null

    val event = classByToString("TimelineProgressEvent(timeline=")
    val timeline = classByToString("TimelineInfo(type=")
    val eventTimeline = event.fieldForLabel("TimelineProgressEvent(timeline=", timeline.type)
    val playhead = timeline.fieldForLabel(", playheadPosition=", "J")
    val zeroPdt = timeline.fieldForLabel(", zeroPositionProgramDateTime=", "J")
    if (playhead.name == zeroPdt.name) {
        throw PatchException("ESPN: playheadPosition and zeroPositionProgramDateTime resolved to the same field")
    }

    val dateRangeMap = manifestDateRangeClass().fieldForLabel(", map=")

    val breakInfo = classByToString("BreakInfo(id=", ", podPosition=")
    val breakStart = breakInfo.fieldForLabel(", startPosition=", "J")
    val breakDuration = breakInfo.fieldForLabel(", duration=", "Ljava/lang/Long;")

    // DisneyMediaPlaybackSession.getBreaks() is now only a coroutine body,
    // <lambda>(session, Continuation), which buildAdBreakData creates.
    val breaksCall = BuildAdBreakDataFingerprint.method.code
        .filter { it.opcode == Opcode.INVOKE_DIRECT || it.opcode == Opcode.INVOKE_DIRECT_RANGE }
        .mapNotNull { it.methodRef }
        .filter {
            it.name == "<init>" && !it.definingClass.startsWith("Lcom/espn/") &&
                it.parameterTypes.size == 2 && it.parameterTypes[1].toString() == "Lkotlin/coroutines/Continuation;"
        }
        .map { it.definingClass }.distinct().singleOrNull()
        ?: throw PatchException("ESPN: could not find the getBreaks coroutine in buildAdBreakData")

    // Mute goes through ESPN's own intent. The helper loads it by name, so check it here.
    val setMuted = classDefByOrNull(SET_MUTED_INTENT)
    if (setMuted?.methods?.any { it.name == "<init>" && it.parameterTypes.map(CharSequence::toString) == listOf("Z") } != true) {
        throw PatchException("ESPN: MediaPlayerIntent.SetMuted(boolean) not found")
    }

    return listOf(
        "timelineEvent" to event.type.toJavaName(),
        "timeline" to eventTimeline.name,
        "playhead" to playhead.name,
        "zeroPdt" to zeroPdt.name,
        "dateRangeMap" to dateRangeMap.name,
        "breaksCall" to breaksCall.toJavaName(),
        "breakStart" to breakStart.name,
        "breakDuration" to breakDuration.name,
        "setMuted" to SET_MUTED_INTENT.toJavaName(),
    ).joinToString(";") { (key, value) -> "$key=$value" }
}

private const val SET_MUTED_INTENT = "Lcom/espn/video/dmp/model/MediaPlayerIntent\$SetMuted;"
