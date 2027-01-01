package app.southstar21.patches.x.layout.navbar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.southstar21.patches.x.shared.FUNCTION2
import app.southstar21.patches.x.shared.MODIFIER
import app.southstar21.patches.x.shared.OBJECT
import app.southstar21.patches.x.shared.call
import app.southstar21.patches.x.shared.classWithString
import app.southstar21.patches.x.shared.code
import app.southstar21.patches.x.shared.field
import app.southstar21.patches.x.shared.fillStub
import app.southstar21.patches.x.shared.forEachOfXs
import app.southstar21.patches.x.shared.isStatic
import app.southstar21.patches.x.shared.method
import app.southstar21.patches.x.shared.orChanged
import app.southstar21.patches.x.shared.takes
import app.southstar21.patches.x.shared.theOnly
import app.southstar21.patches.x.shared.type
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Field
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val NAV_BAR = "Lapp/southstar21/extension/x/navbar/NavBar;"
private const val BRIDGE = "Lapp/southstar21/extension/x/navbar/Bridge;"

/**
 * A row X keeps beside its glass bar: before the instruction at [after], [modifier] holds the row's and [dock]
 * what the row knows of the bar.
 */
internal class DockedRow(val method: Method, val after: Int, val modifier: Int, val dock: Int, val contentAt: Int?, val content: Int)

/** X's box for a reply. */
internal class ReplyBox(
    /** The box while it's only a picture of one, before X has the real one ready. */
    val placeholder: DockedRow,
    /** The real one, which reads what's in it. */
    val real: DockedRow,
    /** What's in it. */
    val content: ClassDef,
    /** Whether there's a text or a picture to send. */
    val filled: Method,
    /** The pictures still on their way in, which only 12.54 has. */
    val waiting: Field?,
)

context(_: BytecodePatchContext)
internal fun findReplyBox(pill: Pill): ReplyBox {
    val content = classWithString("MinimalComposerState(currentUserIdentifier=")
    // The one of its questions that looks at two texts, the one it began with and the one now.
    val filled = content.method("whether the reply box is filled") { method ->
        method.takes() && method.returnType == "Z" &&
            method.code.count { it.opcode == Opcode.IGET_OBJECT && it.field?.type == "Ljava/lang/String;" } == 2
    }

    val lists = content.instanceFields.filter { it.type == "Ljava/util/List;" }
    val waiting = if (lists.isEmpty()) null else lists.theOnly("list of what's on its way into the reply box")

    val glass = pill.method.definingClass.substringBeforeLast('/')
    val home = content.type.substringBeforeLast('/')
    val placeholders = mutableListOf<DockedRow>()
    val real = mutableListOf<DockedRow>()
    forEachOfXs { classDef ->
        if (FUNCTION2 !in classDef.interfaces.map(CharSequence::toString)) return@forEachOfXs
        classDef.methods.filter { it.name == "invoke" && it.takes(OBJECT, OBJECT) && it.implementation != null }.forEach { method ->
            val code = method.code
            code.indices.filter { code[it].besideTheBar(glass) }.forEach { at ->
                val row = dockedRow(method, code, at, glass, content.type)
                if (row.contentAt != null) {
                    real += row
                } else if (classDef.type.substringBeforeLast('/') == home) {
                    placeholders += row
                }
            }
        }
    }
    return ReplyBox(placeholders.theOnly("picture of the reply box"), real.theOnly("reply box beside the bar"), content, filled, waiting)
}

/** X's own `modifier.besideTheBar(dock, gap)`, which moves a row when the glass bar folds. */
private fun Instruction.besideTheBar(glass: String): Boolean {
    val call = call ?: return false
    val types = call.parameterTypes.map(CharSequence::toString)
    return opcode == Opcode.INVOKE_STATIC && call.returnType == MODIFIER && types.size == 3 && types[0] == MODIFIER &&
        types[1].startsWith("Lcom/x/") && types[2] == "I" && call.definingClass.substringBeforeLast('/') == glass
}

private fun dockedRow(method: Method, code: List<Instruction>, at: Int, glass: String, content: String): DockedRow {
    val result = code.getOrNull(at + 1)
    if (result?.opcode != Opcode.MOVE_RESULT_OBJECT) null.orChanged("the row beside the glass bar")
    val modifier = (result as OneRegisterInstruction).registerA
    val dock = (code[at] as FiveRegisterInstruction).registerD
    if (modifier == dock || modifier > 15) null.orChanged("the row beside the glass bar and the bar, each in a register")
    // R8 may have put other functions in the same method: only up to the next return, and the next such row.
    val end = (at + 2 until code.size).firstOrNull { code[it].besideTheBar(glass) || code[it].opcode.name.startsWith("return") } ?: code.size
    val contentAt = (at + 2 until end).firstOrNull { code[it].opcode == Opcode.CHECK_CAST && code[it].type == content }
    val register = contentAt?.let { (code[it] as OneRegisterInstruction).registerA } ?: 0
    return DockedRow(method, at + 2, modifier, dock, contentAt?.plus(1), register)
}

context(_: BytecodePatchContext)
internal fun hookReplyBox(box: ReplyBox, lower: Method) {
    listOf(box.placeholder, box.real).forEach { row ->
        mutable(row.method).apply {
            // From the last to the first, so that the first stays where it is.
            row.contentAt?.let {
                addInstructions(it, "invoke-static/range { v${row.content} .. v${row.content} }, $NAV_BAR->replyContent($OBJECT)V")
            }
            addInstructions(
                row.after,
                """
                    invoke-static { v${row.modifier}, v${row.dock} }, $NAV_BAR->replyBox($OBJECT$OBJECT)$OBJECT
                    move-result-object v${row.modifier}
                    check-cast v${row.modifier}, $MODIFIER
                """,
            )
        }
    }
    val orWaiting = box.waiting?.let {
        """
            if-nez v0, :filled
            iget-object v0, p0, $it
            invoke-interface { v0 }, Ljava/util/List;->isEmpty()Z
            move-result v0
            xor-int/lit8 v0, v0, 0x1
            :filled
        """
    }.orEmpty()
    fillStub(
        BRIDGE,
        "replyFilled",
        1,
        """
            check-cast p0, ${box.content.type}
            invoke-virtual { p0 }, ${box.filled}
            move-result v0
            $orWaiting
            return v0
        """,
    )
    fillStub(
        BRIDGE,
        "lower",
        0,
        """
            check-cast p0, ${lower.definingClass}
            invoke-virtual { p0, p1 }, $lower
            return-void
        """,
    )
    fillStub(BRIDGE, "hasReplyBox", 1, "const/4 v0, 0x1\nreturn v0")
}
