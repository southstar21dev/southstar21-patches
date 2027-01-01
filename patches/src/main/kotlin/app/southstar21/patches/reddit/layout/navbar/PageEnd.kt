package app.southstar21.patches.reddit.layout.navbar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.southstar21.patches.reddit.shared.OBJECT
import app.southstar21.patches.reddit.shared.classOf
import app.southstar21.patches.reddit.shared.classWithString
import app.southstar21.patches.reddit.shared.code
import app.southstar21.patches.reddit.shared.field
import app.southstar21.patches.reddit.shared.fillStub
import app.southstar21.patches.reddit.shared.isAdded
import app.southstar21.patches.reddit.shared.isStatic
import app.southstar21.patches.reddit.shared.method
import app.southstar21.patches.reddit.shared.mutable
import app.southstar21.patches.reddit.shared.orChanged
import app.southstar21.patches.reddit.shared.parameters1
import app.southstar21.patches.reddit.shared.string
import app.southstar21.patches.reddit.shared.takes
import app.southstar21.patches.reddit.shared.theOnly
import app.southstar21.patches.reddit.shared.toStringCode
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter

private const val PAGE_END = "Lapp/southstar21/extension/reddit/bar/PageEnd;"
private const val PADDING = "Lapp/southstar21/extension/reddit/bar/PageEnd\$Padding;"
private const val BRIDGE = "Lapp/southstar21/extension/reddit/Bridge;"
private const val ORIENTATION = "Landroidx/compose/foundation/gestures/Orientation;"
private const val LAZY = "Landroidx/compose/foundation/lazy/"

/** What it takes to let a page that Reddit ends above its bar go on behind ours. */
internal class PageEnds(
    /** Places a page, and what it reads there: the page's screen, and whether the page ends above the bar. */
    val places: Method,
    val screen: FieldReference,
    val above: FieldReference,
    /** Compose's one function all lazy lists end up in: modifier, state, padding, reversed, vertical. */
    val list: Method,
    /** What makes something scroll as a whole: modifier, state, in newer versions whether it may be, and vertical last. */
    val scroll: Method,
    /** Paddings are of this interface. One is made of four numbers, and there's a modifier with it. */
    val padding: String,
    val bottom: Method,
    val made: Method,
    val padded: Method,
)

context(patchContext: BytecodePatchContext)
internal fun findPageEnds(modifier: String): PageEnds {
    val places = findPlaces(classOf(BOTTOM_NAV_SCREEN))
    val entry = places.parameters1[0]
    val screen = places.code.filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.field }
        .filter { it.definingClass == entry && it.type.startsWith("Lcom/reddit/navstack/") }.theOnly("page that is placed")
    // How a page wants the bar is all booleans, given to it as such. The third says whether it ends above.
    val wishes = places.code.filter { it.opcode == Opcode.IGET_BOOLEAN }.mapNotNull { it.field?.definingClass }.distinct()
        .filter { type -> classOf(type).instanceFields.let { fields -> fields.count() >= 4 && fields.all { it.type == "Z" } } }
        .theOnly("wishes of a page about the bar")
    val made = classOf(wishes).methods.filter { method ->
        method.name == "<init>" && method.code.count { it.opcode == Opcode.IPUT_BOOLEAN } > 0
    }.theOnly("constructor of the wishes of a page")
    val third = made.parameters1.withIndex().filter { it.value == "Z" }.getOrNull(2).orChanged("whether a page ends above the bar").index
    val register = made.implementation!!.registerCount - made.parameterTypes.size + third
    val above = made.code.filter { it.opcode == Opcode.IPUT_BOOLEAN && (it as TwoRegisterInstruction).registerA == register }
        .mapNotNull { it.field }.theOnly("whether a page ends above the bar")
    places.code.filter { it.opcode == Opcode.IGET_BOOLEAN && it.field == above }.theOnly("look at whether a page ends above the bar")

    val given = classWithString("PaddingValues(start=")
    val padding = given.interfaces.map { it.toString() }.theOnly("kind of padding")
    val below = given.toStringCode().dropWhile { it.string != ", bottom=" }.firstNotNullOfOrNull { it.field }.orChanged("padding below")
    val bottomOf = given.method("padding below") { method ->
        method.returnType == "F" && method.parameterTypes.isEmpty() && method.code.any { it.field == below }
    }
    val lists = mutableListOf<Method>()
    val scrolls = mutableListOf<Method>()
    val padded = mutableListOf<Method>()
    patchContext.classDefForEach { classDef ->
        for (method in classDef.methods) {
            if (!method.isStatic || method.isAdded || method.returnType != modifier) continue
            if (method.takes(modifier, padding)) padded += method
            val takes = method.parameters1
            if (takes.size in 3..4 && takes[0] == modifier && takes.drop(2).all { it == "Z" } && method.implementation != null) {
                val turned = method.code.filter { it.opcode == Opcode.SGET_OBJECT }.mapNotNull { it.field }
                    .filter { it.type == ORIENTATION }.map { it.name }
                if (turned.toSet() == setOf("Vertical", "Horizontal")) scrolls += method
            }
        }
        if (!classDef.type.startsWith(LAZY) || '/' in classDef.type.removePrefix(LAZY)) return@classDefForEach
        classDef.methods.filterTo(lists) {
            val types = it.parameters1
            it.isStatic && it.returnType == "V" && types.size > 5 && types[0] == modifier && types[1].startsWith(LAZY) &&
                types[2] == padding && types[3] == "Z" && types[4] == "Z"
        }
    }
    return PageEnds(
        places = places,
        screen = screen,
        above = above,
        list = lists.theOnly("lazy list"),
        scroll = scrolls.theOnly("way to scroll something"),
        made = given.method("constructor") { it.name == "<init>" && it.takes("F", "F", "F", "F") },
        padded = padded.theOnly("modifier with a padding"),
        padding = padding,
        bottom = classOf(padding).method("padding below") { it.name == bottomOf.name && it.parameterTypes.isEmpty() },
    )
}

context(patchContext: BytecodePatchContext)
internal fun hookPageEnds(ends: PageEnds, modifier: String) {
    mutable(ends.places).apply {
        after(Opcode.IGET_BOOLEAN, ends.above) { register ->
            """
                invoke-static/range { v$register .. v$register }, $PAGE_END->above(Z)Z
                move-result v$register
            """
        }
        after(Opcode.IGET_OBJECT, ends.screen) { register -> "invoke-static/range { v$register .. v$register }, $PAGE_END->page($OBJECT)V" }
    }
    mutable(ends.list).addInstructions(
        0,
        """
            invoke-static/range { p1 .. p4 }, $PAGE_END->list($OBJECT${OBJECT}ZZ)V
            invoke-static/range { p0 .. p0 }, $PAGE_END->listModifier($OBJECT)$OBJECT
            move-result-object p0
            check-cast p0, $modifier
            invoke-static/range { p2 .. p2 }, $PAGE_END->listPadding($OBJECT)$OBJECT
            move-result-object p2
            check-cast p2, ${ends.padding}
        """,
    )
    mutable(ends.scroll).apply {
        instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_OBJECT }.map { it.index }.reversed().forEach { at ->
            val register = (instructions[at] as OneRegisterInstruction).registerA
            // In the return's place, which jumps may lead to.
            replaceInstruction(at, "invoke-static/range { v$register .. v$register }, $PAGE_END->scrolled($OBJECT)$OBJECT")
            addInstructions(
                at + 1,
                """
                    move-result-object v$register
                    check-cast v$register, $modifier
                    return-object v$register
                """,
            )
        }
        addInstructions(
            0,
            """
                invoke-static { p0, p1, p${ends.scroll.parameterTypes.size - 1} }, $PAGE_END->scroll($OBJECT${OBJECT}Z)$OBJECT
                move-result-object p0
                check-cast p0, $modifier
            """,
        )
    }
    fillStub(
        BRIDGE,
        "startPadding",
        5,
        """
            new-instance v0, ${ends.made.definingClass}
            move v1, p0
            const/4 v2, 0x0
            const/4 v3, 0x0
            const/4 v4, 0x0
            invoke-direct/range { v0 .. v4 }, ${ends.made}
            return-object v0
        """,
    )
    fillStub(
        BRIDGE,
        "noPadding",
        5,
        """
            new-instance v0, ${ends.made.definingClass}
            const/4 v1, 0x0
            const/4 v2, 0x0
            const/4 v3, 0x0
            const/4 v4, 0x0
            invoke-direct/range { v0 .. v4 }, ${ends.made}
            return-object v0
        """,
    )
    fillStub(
        BRIDGE,
        "padded",
        1,
        """
            check-cast p0, $modifier
            check-cast p1, ${ends.padding}
            invoke-static { p0, p1 }, ${ends.padded}
            move-result-object v0
            return-object v0
        """,
    )
    // Ours is a padding like Reddit's: each question goes on to that, and the one for the room below gets more.
    patchContext.mutableClassDefBy(PADDING).apply {
        interfaces.add(ends.padding)
        for (asked in classOf(ends.padding).methods.filter { AccessFlags.ABSTRACT.isSet(it.accessFlags) }) {
            if (asked.returnType != "F" || asked.parameterTypes.size > 1) null.orChanged("the padding")
            val with = if (asked.parameterTypes.isEmpty()) "v0" else "v0, p1"
            val more = if (asked.name == ends.bottom.name && asked.parameterTypes.isEmpty()) {
                """
                    invoke-virtual { p0, v0 }, $PADDING->bottom(F)F
                    move-result v0
                """
            } else {
                ""
            }
            methods.add(
                ImmutableMethod(
                    PADDING,
                    asked.name,
                    asked.parameterTypes.map { ImmutableMethodParameter(it.toString(), null, null) },
                    "F",
                    AccessFlags.PUBLIC.value or AccessFlags.FINAL.value,
                    null,
                    null,
                    MutableMethodImplementation(2 + asked.parameterTypes.size),
                ).toMutable().apply {
                    addInstructions(
                        0,
                        """
                            iget-object v0, p0, $PADDING->theirs:$OBJECT
                            check-cast v0, ${ends.padding}
                            invoke-interface { $with }, $asked
                            move-result v0
                            $more
                            return v0
                        """,
                    )
                },
            )
        }
    }
}

/** Puts what [smali] makes of the register behind the only place that reads [field]. */
private fun MutableMethod.after(opcode: Opcode, field: FieldReference, smali: (Int) -> String) {
    val at = instructions.withIndex().filter { it.value.opcode == opcode && it.value.field == field }.map { it.index }.theOnly("look at $field")
    addInstructions(at + 1, smali((instructions[at] as TwoRegisterInstruction).registerA))
}
