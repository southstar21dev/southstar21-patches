package app.southstar21.patches.chrome.layout.bar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.southstar21.patches.chrome.shared.call
import app.southstar21.patches.chrome.shared.classOf
import app.southstar21.patches.chrome.shared.classWithString
import app.southstar21.patches.chrome.shared.code
import app.southstar21.patches.chrome.shared.fillStub
import app.southstar21.patches.chrome.shared.has
import app.southstar21.patches.chrome.shared.method
import app.southstar21.patches.chrome.shared.mutable
import app.southstar21.patches.chrome.shared.orChanged
import app.southstar21.patches.chrome.shared.parameters1
import app.southstar21.patches.chrome.shared.takes
import app.southstar21.patches.chrome.shared.theOnly
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val LAYER = "Lapp/southstar21/extension/chrome/BottomLayer;"

/** Chrome's stack of what stands at the bottom, and what one layer of it has to answer. */
internal class BottomControls(
    val stacker: ClassDef,
    val update: Method,
    val add: Method,
    /** Whether the layer of a type is there. */
    val shown: Method,
    /** Whether it is on its way to another height, a field of the stacker. */
    val moves: String,
    /** The window's context, a field of the stacker. */
    val context: String,
    val layer: ClassDef,
    val height: String,
    val visibility: String,
    val scroll: String,
    val moved: String,
)

context(_: BytecodePatchContext)
internal fun findBottomControls(): BottomControls {
    // The name it logs under. Its own two methods below keep their names.
    val stacker = classWithString("cr_BotControlsStacker")
    val update = stacker.method("requestLayerUpdate") { it.name == "requestLayerUpdate" && it.takes("Z") }
    val add = stacker.method("addLayer") { it.name == "addLayer" && it.parameterTypes.size == 1 }
    val shown = stacker.method("isLayerVisible") { it.name == "isLayerVisible" && it.takes("I") && it.returnType == "Z" }
    val layer = classOf(add.parameters1.single())
    fun Method.asked() = code.mapNotNull { it.call }.filter { it.definingClass == layer.type && it.has("I") }.map { it.name }.distinct()

    // Its four questions with a number for an answer: the type keeps its name, the others go by who asks.
    val questions = layer.methods.filter { AccessFlags.ABSTRACT.isSet(it.accessFlags) && it.returnType == "I" && it.parameterTypes.isEmpty() }.map { it.name }
    if (questions.size != 4 || "getType" !in questions) null.orChanged("the layers' four questions (found $questions)")
    // What is under a layer of a type, all heights added up.
    val height = stacker.method("sum of the heights") { it.takes("I") && it.returnType == "I" }.asked().theOnly("height of a layer")
    // First thing on an update: which layers are there.
    val measure = update.code.mapNotNull { it.call }.first { it.definingClass == stacker.type && it.has("V") }
    val visibility = stacker.method("measuring of the layers") { it.name == measure.name && it.takes() }.asked().first()
    val scroll = (questions - setOf("getType", height, visibility)).theOnly("scroll behavior of a layer")
    val moved = layer.method("offset of a layer") { it.takes("I") && it.returnType == "V" }
    val context = stacker.instanceFields.filter { it.type == "Landroid/content/Context;" }.theOnly("context in the stacker")
    // Set when a move starts and cleared when it ends, by a method for each: the only one two such methods write.
    val moves = stacker.methods.filter { it.takes() && it.returnType == "V" }.flatMap { method ->
        method.code.filter { it.opcode == Opcode.IPUT_BOOLEAN }
            .map { (it as ReferenceInstruction).reference as FieldReference }
            .filter { it.definingClass == stacker.type }.map { it.name }.distinct()
    }.groupingBy { it }.eachCount().filterValues { it == 2 }.keys.theOnly("field for a move in the stacker")
    return BottomControls(stacker, update, add, shown, moves, context.name, layer, height, visibility, scroll, moved.name)
}

/** Makes the extension's layer one of Chrome's, and tells the extension about each window's stack. */
context(patchContext: BytecodePatchContext)
internal fun hookBottomControls(controls: BottomControls) {
    val ours = patchContext.mutableClassDefBy(LAYER)
    ours.interfaces.add(controls.layer.type)
    fun answer(name: String, parameters: List<String>, returnType: String, smali: String) {
        ours.methods.add(
            ImmutableMethod(
                LAYER,
                name,
                parameters.map { ImmutableMethodParameter(it, null, null) },
                returnType,
                AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
                null,
                null,
                MutableMethodImplementation(2 + parameters.size),
            ).toMutable().apply { addInstructions(0, smali) },
        )
    }
    mapOf(
        "getType" to "$LAYER->layerType()I",
        controls.height to "$LAYER->layerHeight()I",
        controls.visibility to "$LAYER->layerVisibility()I",
        controls.scroll to "$LAYER->layerScroll()I",
    ).forEach { (theirs, own) ->
        answer(
            theirs,
            emptyList(),
            "I",
            """
                invoke-virtual { p0 }, $own
                move-result v0
                return v0
            """,
        )
    }
    answer(
        controls.moved,
        listOf("I"),
        "V",
        """
            invoke-virtual { p0, p1 }, $LAYER->layerMoved(I)V
            return-void
        """,
    )

    val stacker = controls.stacker.type
    fillStub(
        BRIDGE,
        "layerVisible",
        0,
        """
            check-cast p0, $stacker
            invoke-virtual { p0, p1 }, $stacker->${controls.shown.name}(I)Z
            move-result p0
            return p0
        """,
    )
    fillStub(
        BRIDGE,
        "layersMove",
        0,
        """
            check-cast p0, $stacker
            iget-boolean p0, p0, $stacker->${controls.moves}:Z
            return p0
        """,
    )
    fillStub(
        BRIDGE,
        "addLayer",
        0,
        """
            check-cast p0, $stacker
            check-cast p1, ${controls.layer.type}
            invoke-virtual { p0, p1 }, $stacker->${controls.add.name}(${controls.layer.type})V
            return-void
        """,
    )
    fillStub(
        BRIDGE,
        "updateLayers",
        0,
        """
            check-cast p0, $stacker
            invoke-virtual { p0, p1 }, $stacker->${controls.update.name}(Z)V
            return-void
        """,
    )
    mutable(controls.update).addInstructions(
        0,
        """
            iget-object v0, p0, $stacker->${controls.context}:Landroid/content/Context;
            invoke-static { p0, v0 }, $HOOKS->onStacker(Ljava/lang/Object;Landroid/content/Context;)V
        """,
    )
}

/** Chrome's own layer behind the gesture handle: a strip in the page's color, under a page that isn't made for the screen's edge. */
internal class GestureStrip(val visibility: Method, val stacker: String)

private const val GESTURE_TYPE = 5

context(patchContext: BytecodePatchContext)
internal fun findGestureStrip(controls: BottomControls): GestureStrip {
    val strips = mutableListOf<ClassDef>()
    patchContext.classDefForEach { type ->
        if (controls.layer.type !in type.interfaces) return@classDefForEach
        val number = type.methods.single { it.name == "getType" && it.takes() }.code.firstOrNull() as? NarrowLiteralInstruction
        if (number?.narrowLiteral == GESTURE_TYPE) strips += type
    }
    val strip = strips.theOnly("layer behind the gesture handle")
    val stacker = strip.instanceFields.filter { it.type == controls.stacker.type }.theOnly("stack in the layer behind the gesture handle")
    return GestureStrip(strip.method("visibility") { it.name == controls.visibility && it.takes() }, stacker.name)
}

/** Has the strip gone while pages run on behind our bar. */
context(_: BytecodePatchContext)
internal fun hookGestureStrip(controls: BottomControls, strip: GestureStrip) {
    mutable(strip.visibility).addInstructionsWithLabels(
        0,
        """
            iget-object v0, p0, ${strip.visibility.definingClass}->${strip.stacker}:${controls.stacker.type}
            invoke-static { v0 }, $HOOKS->noStrip(Ljava/lang/Object;)Z
            move-result v0
            if-eqz v0, :as_ever
            const/4 v0, 0x1
            return v0
            :as_ever
            nop
        """,
    )
}
