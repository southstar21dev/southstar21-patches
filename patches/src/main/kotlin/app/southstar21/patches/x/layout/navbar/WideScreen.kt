package app.southstar21.patches.x.layout.navbar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.BytecodePatchContext
import app.southstar21.patches.x.shared.COMPOSER
import app.southstar21.patches.x.shared.call
import app.southstar21.patches.x.shared.classWithString
import app.southstar21.patches.x.shared.code
import app.southstar21.patches.x.shared.field
import app.southstar21.patches.x.shared.forEachOfXs
import app.southstar21.patches.x.shared.isStatic
import app.southstar21.patches.x.shared.orChanged
import app.southstar21.patches.x.shared.parameters1
import app.southstar21.patches.x.shared.theOnly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

/**
 * X has its tabs at the side of a wide screen (a tablet, an unfolded phone) and no bar at all. Two places decide that:
 * one for what's composed, handed on to every page, and one for how many pages are beside each other.
 */
internal class WideScreen(
    val composed: Method,
    /** Where [composed] has asked for the window's width, with the answer in [register]. */
    val after: Int,
    val register: Int,
    val panes: Method,
)

context(_: BytecodePatchContext)
internal fun findWideScreen(): WideScreen {
    val devices = classWithString("LARGE") { classDef ->
        classDef.superclass == "Ljava/lang/Enum;" && classDef.staticFields.filter { it.type == classDef.type }.map { it.name }.toSet() == setOf("PHONE", "LARGE")
    }.type
    val asking = mutableListOf<Method>()
    forEachOfXs { classDef ->
        asking += classDef.methods.filter { method ->
            method.isStatic && method.implementation != null && method.code.any { it.field?.definingClass == devices && it.field?.name == "LARGE" }
        }
    }
    val panes = asking.filter { it.returnType == "Z" && it.parameters1.size == 3 && it.parameters1.take(2) == listOf(devices, "Z") }
        .theOnly("answer whether X shows two pages beside each other")
    if ((panes.implementation?.registerCount ?: 0) <= panes.parameters1.size) null.orChanged("a free register in it")
    // Beside the other one, X has the width it asks for, and what hands the answer to every page.
    val home = panes.definingClass
    val composed = asking.filter { method -> COMPOSER in method.parameters1 && method.code.any { it.opcode == Opcode.SGET_OBJECT && it.field?.definingClass == home } }
        .theOnly("what tells X's pages that the screen is wide")
    val code = composed.code
    val at = code.withIndex().filter { (_, one) ->
        val call = one.call
        call?.definingClass == home && call.returnType == "Z" && call.parameterTypes.map(CharSequence::toString) == listOf(COMPOSER)
    }.theOnly("question for the window's width").index
    val result = code.getOrNull(at + 1)
    if (result?.opcode != Opcode.MOVE_RESULT) null.orChanged("the answer to the question for the window's width")
    return WideScreen(composed, at + 2, (result as OneRegisterInstruction).registerA, panes)
}

context(_: BytecodePatchContext)
internal fun hookWideScreen(screen: WideScreen, navBar: String) {
    val register = screen.register
    mutable(screen.composed).addInstructions(
        screen.after,
        """
            invoke-static/range { v$register .. v$register }, $navBar->wide(Z)Z
            move-result v$register
        """,
    )
    mutable(screen.panes).addInstructionsWithLabels(
        0,
        """
            const/4 v0, 0x1
            invoke-static { v0 }, $navBar->wide(Z)Z
            move-result v0
            if-nez v0, :original
            return v0
            :original
            nop
        """,
    )
}
