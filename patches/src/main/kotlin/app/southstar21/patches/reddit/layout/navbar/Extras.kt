package app.southstar21.patches.reddit.layout.navbar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.southstar21.patches.reddit.shared.FUNCTION0
import app.southstar21.patches.reddit.shared.OBJECT
import app.southstar21.patches.reddit.shared.call
import app.southstar21.patches.reddit.shared.classOf
import app.southstar21.patches.reddit.shared.classWithString
import app.southstar21.patches.reddit.shared.code
import app.southstar21.patches.reddit.shared.hasString
import app.southstar21.patches.reddit.shared.isStatic
import app.southstar21.patches.reddit.shared.method
import app.southstar21.patches.reddit.shared.mutable
import app.southstar21.patches.reddit.shared.parameters1
import app.southstar21.util.markExtensionIncluded
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction

private const val SEARCH = "Lapp/southstar21/extension/reddit/bar/SearchButton;"
private const val SIDE = "Lapp/southstar21/extension/reddit/bar/PageSide;"

/** Kotlin's name of the function that Home hands to its search icon. */
private const val OPENS_SEARCH = "navigateToSearch()V"
private const val MATERIALIZES = "Landroidx/compose/ui/b;"
private const val CONTENT = "Landroidx/compose/runtime/internal/a;"

/** The constructor of what the search icon at the top of Home runs. */
context(_: BytecodePatchContext)
internal fun findSearch(): Method = classWithString(OPENS_SEARCH) { classDef -> FUNCTION0 in classDef.interfaces.map { it.toString() } }
    .method("constructor") { it.name == "<init>" && it.takesOne() && it.hasString(OPENS_SEARCH) }

private fun Method.takesOne() = parameters1 == listOf(OBJECT)

context(_: BytecodePatchContext)
internal fun hookSearch(made: Method) {
    mutable(made).apply {
        instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }.map { it.index }.reversed().forEach { at ->
            // In the return's place, which jumps may lead to.
            replaceInstruction(at, "invoke-static/range { p0 .. p0 }, $SEARCH->made($OBJECT)V")
            addInstructions(at + 1, "return-void")
        }
    }
    markExtensionIncluded(SEARCH)
}

/** The screen with Reddit's bar, and where it has the modifier of all of it, in which register. */
internal class ScreenLayout(val screen: Method, val at: Int, val modifier: Int)

/**
 * The screen lays itself out in one of two ways: with a rail at the side, which has a method of its own (the rail, the
 * page and what's over them, each a content) and never shows with our bar, or as on a phone, written out right after.
 */
context(_: BytecodePatchContext)
internal fun findScreenLayout(modifier: String): ScreenLayout {
    val rail = classOf(BOTTOM_NAV_SCREEN).method("layout with the rail") {
        val types = it.parameters1
        !it.isStatic && it.returnType == "V" && it.implementation != null && types.lastOrNull() == "I" &&
            types.count { type -> type == CONTENT } == 3 && types.count { type -> type == modifier } == 1
    }
    fun Instruction.isRail() = call?.let {
        it.definingClass == rail.definingClass && it.name == rail.name && it.parameterTypes.map(Any::toString) == rail.parameters1
    } == true
    val screen = classOf(BOTTOM_NAV_SCREEN).method("screen with the bar") { it.implementation != null && it.code.any(Instruction::isRail) }
    val from = screen.code.indexOfFirst(Instruction::isRail)
    // Compose makes a layout's modifier ready first of all.
    val at = screen.code.withIndex().firstOrNull { (index, it) ->
        index > from && it.opcode == Opcode.INVOKE_STATIC && it.call?.definingClass == MATERIALIZES &&
            it.call?.returnType == modifier && it.call?.parameterTypes?.map(Any::toString)?.let { types -> types.size == 2 && types[1] == modifier } == true
    } ?: throw PatchException("The layout of the screen with the bar wasn't found")
    return ScreenLayout(screen, at.index, (at.value as FiveRegisterInstruction).registerD)
}

context(_: BytecodePatchContext)
internal fun hookScreenLayout(layout: ScreenLayout, modifier: String) {
    mutable(layout.screen).addInstructions(
        layout.at,
        """
            invoke-static { v${layout.modifier} }, $SIDE->modifier($OBJECT)$OBJECT
            move-result-object v${layout.modifier}
            check-cast v${layout.modifier}, $modifier
        """,
    )
    markExtensionIncluded(SIDE)
}
