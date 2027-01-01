package app.southstar21.patches.reddit.layout.navbar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.smali.ExternalLabel
import app.southstar21.patches.reddit.shared.OBJECT
import app.southstar21.patches.reddit.shared.call
import app.southstar21.patches.reddit.shared.classOf
import app.southstar21.patches.reddit.shared.classWithString
import app.southstar21.patches.reddit.shared.code
import app.southstar21.patches.reddit.shared.field
import app.southstar21.patches.reddit.shared.fieldOfType
import app.southstar21.patches.reddit.shared.fillStub
import app.southstar21.patches.reddit.shared.isAdded
import app.southstar21.patches.reddit.shared.isStatic
import app.southstar21.patches.reddit.shared.made
import app.southstar21.patches.reddit.shared.method
import app.southstar21.patches.reddit.shared.mutable
import app.southstar21.patches.reddit.shared.orChanged
import app.southstar21.patches.reddit.shared.parameters1
import app.southstar21.patches.reddit.shared.string
import app.southstar21.patches.reddit.shared.takes
import app.southstar21.patches.reddit.shared.theOnly
import app.southstar21.patches.reddit.shared.toStringCode
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val ROW = "Lapp/southstar21/extension/reddit/SidebarRow;"
private const val BRIDGE = "Lapp/southstar21/extension/reddit/Bridge;"
private const val OPENER = "Lapp/southstar21/extension/reddit/bar/SidebarOpener;"
private const val SIDEBAR_HELPERS = "Lcom/reddit/screens/drawer/helper/"
private const val CONTEXT = "Landroid/content/Context;"
private const val SIDEBAR = "Lcom/reddit/screens/drawer/community/CommunityDrawerScreen;"
private const val SHOWS_LIST = "Lcom/reddit/screens/drawer/community/CommunityDrawerPresenter\$bindListOnView$2;"
private const val DRAWER_LAYOUT = "Landroidx/drawerlayout/widget/DrawerLayout;"
private const val ROW_TEXT = "Lcom/reddit/ui/DrawableSizeTextView;"
private const val COMPOSED = "Lcom/reddit/screen/RedditComposeView;"
private const val VIEW = "Landroid/view/View;"
private const val LIST = "Ljava/util/List;"
private const val STRING = "Ljava/lang/String;"
private const val BITMAP = "Landroid/graphics/Bitmap;"

/** Gravity.START, the side Reddit's sidebar is on. */
private const val START = 0x800003

/** Our row's id in the list. Reddit counts its own up from 0. */
private const val ID = "-0x2121212121212121L"

/** Reddit's sidebar with the communities, a list of rows, and how it closes. */
internal class Sidebar(
    /** A row with an icon and a line of text: it's made of whether it has a badge, its text, its icon and its id. */
    val row: String,
    /** Where the list is put together, and what keeps it. */
    val lists: Method,
    val list: FieldReference,
    /** Where taps on rows arrive, and what tells their place in the list. */
    val taps: Method,
    val place: MethodReference,
    /** Where an ordinary view of a [row] is filled. */
    val fills: RowView,
    /** Older versions can also compose a row. */
    val composed: ComposedRow?,
    val close: MethodReference,
)

/** Where a view gets its row, at [at] in [method]: the registers with the row and what holds the view, and two to spare. */
internal class RowView(val method: Method, val at: Int, val row: String, val holder: String, val free: List<String>, val view: FieldReference)

internal class ComposedRow(
    val view: RowView,
    /** The composables of a row that look its text up, and the one that looks its icon up. */
    val says: List<Method>,
    val pictures: Method,
    val textOf: FieldReference,
    val iconOf: FieldReference,
    val text: MethodReference,
    val painter: MethodReference,
    /** Makes a Compose picture of a bitmap, and a painter of that. */
    val image: MethodReference,
    val imagePainter: MethodReference,
)

/** What opens the sidebar for a screen of Reddit's, as its menu button does: made with the screen, asked with a context. */
internal class SidebarHelper(val made: Method, val open: Method)

context(patchContext: BytecodePatchContext)
internal fun findSidebarHelper(): SidebarHelper {
    val opens = mutableListOf<Method>()
    patchContext.classDefForEach { classDef ->
        if (!classDef.type.startsWith(SIDEBAR_HELPERS)) return@classDefForEach
        classDef.methods.filterTo(opens) { method ->
            !method.isStatic && !method.isAdded && method.takes(CONTEXT) && method.returnType == "V" && method.implementation != null &&
                method.code.any { it.call?.parameterTypes?.map(Any::toString)?.contains(DRAWER_LAYOUT) == true }
        }
    }
    val open = opens.theOnly("way to open the sidebar")
    return SidebarHelper(classOf(open.definingClass).method("constructor") { it.name == "<init>" }, open)
}

context(_: BytecodePatchContext)
internal fun hookSidebarHelper(helper: SidebarHelper) {
    mutable(helper.made).apply {
        val at = instructions.withIndex().filter { it.value.call?.name == "<init>" && it.value.call?.definingClass == OBJECT }
            .map { it.index }.theOnly("start of the sidebar's helper")
        addInstructions(at + 1, "invoke-static/range { p0 .. p0 }, $OPENER->made($OBJECT)V")
    }
    fillStub(
        BRIDGE,
        "openSidebar",
        0,
        """
            check-cast p0, ${helper.open.definingClass}
            invoke-virtual { p0, p1 }, ${helper.open}
            return-void
        """,
    )
}

context(_: BytecodePatchContext)
internal fun findSidebar(): Sidebar {
    val row = classWithString("CTAItemUiModel(uniqueId=")
    row.method("constructor") { it.name == "<init>" && it.takes("Z", "I", "I", "J") }

    val shows = classOf(SHOWS_LIST).method("way to show the sidebar's list") { it.name == "invokeSuspend" }.code
    val list = shows.mapNotNull { it.field }.filter { it.type == LIST }.distinct().theOnly("list of the sidebar")
    val presenter = classOf(list.definingClass)
    val lists = presenter.method("maker of the sidebar's list") { method ->
        method.name != "<init>" && method.implementation != null && method.code.any { it.keeps(list) }
    }
    val taps = presenter.method("way for taps in the sidebar") { method ->
        method.returnType == "V" && method.parameterTypes.size == 1 && method.implementation != null &&
            method.code.any { it.field == list } && method.code.any { it.call?.definingClass == LIST && it.call?.name == "get" }
    }
    val place = taps.code.mapNotNull { it.call }
        .filter { it.definingClass == taps.parameters1[0] && it.returnType == "I" && it.parameterTypes.isEmpty() }
        .distinct().theOnly("place of a tapped row")

    val adapter = classOf(
        shows.filter { it.opcode == Opcode.CHECK_CAST }.map { (it as ReferenceInstruction).reference.toString() }
            .theOnly("adapter of the sidebar"),
    )
    val views = adapter.methods.filter { it.implementation != null }.flatMap { method ->
        method.code.withIndex().filter { (_, it) ->
            it.opcode == Opcode.CHECK_CAST && (it as ReferenceInstruction).reference.toString() == row.type
        }.map { rowView(method, it.index, row) }
    }
    val fills = views.filter { it.view.type == ROW_TEXT }.theOnly("sidebar row in $ROW_TEXT")
    val composes = views.filter { it.view.type == COMPOSED }
    if (taps.locals < 2) throw PatchException("Reddit changed: the sidebar's methods have no registers to spare.")

    // The screen closes itself by the side it's on, after a tap on a community.
    val close = classOf(SIDEBAR).methods.filter { method ->
        method.implementation != null && method.returnType == "V" && method.parameterTypes.isEmpty() &&
            method.code.any { (it as? NarrowLiteralInstruction)?.narrowLiteral == START }
    }.flatMap { method -> method.code.mapNotNull { it.call } }
        .filter { it.definingClass == DRAWER_LAYOUT && it.returnType == "V" && it.parameterTypes.map(Any::toString) == listOf("I") }
        .distinctBy { it.name }.theOnly("way to close the sidebar")

    val composed = if (composes.isEmpty()) null else composedRow(row, composes.theOnly("sidebar row in $COMPOSED"))
    return Sidebar(row.type, lists, list, taps, place, fills, composed, close)
}

/** What gets the row that is cast at [cast]: the adapter fills the view itself, or older versions' holder of the view does. */
context(_: BytecodePatchContext)
private fun rowView(method: Method, cast: Int, row: ClassDef): RowView {
    val code = method.code
    val register = (code[cast] as OneRegisterInstruction).registerA
    val first = code.getOrNull(cast + 1)
    val view = first?.field
    if (first != null && view != null && first.opcode == Opcode.IGET_OBJECT && (view.type == ROW_TEXT || view.type == COMPOSED)) {
        val read = first as TwoRegisterInstruction
        // Reddit writes to these two next, so nothing is in them.
        val free = listOfNotNull(read.registerA, (code[cast + 2] as? TwoRegisterInstruction)?.takeIf { code[cast + 2].opcode == Opcode.IGET }?.registerA)
        if (register in free || read.registerB in free || register > 15 || (view.type == ROW_TEXT && free.distinct().size < 2)) {
            throw PatchException("Reddit changed: the sidebar's rows have no registers to spare.")
        }
        return RowView(method, cast + 1, "v$register", "v${read.registerB}", free.map { "v$it" }, view)
    }
    val call = first?.call?.takeIf { it.returnType == "V" && it.parameterTypes.map(Any::toString) == listOf(row.type) }
        .orChanged("view of a sidebar row")
    val holder = classOf(call.definingClass)
    val fills = holder.method("way to fill a sidebar row") { it.takes(row.type) && it.returnType == "V" }
    if (fills.locals < 2) throw PatchException("Reddit changed: the sidebar's rows have no registers to spare.")
    val held = holder.instanceFields.filter { it.type == ROW_TEXT || it.type == COMPOSED }.theOnly("sidebar row in ${holder.type}")
    return RowView(fills, 0, "p1", "p0", listOf("v0", "v1"), held)
}

context(_: BytecodePatchContext)
private fun composedRow(row: ClassDef, view: RowView): ComposedRow {
    val textOf = row.printed(", titleResId=")
    val iconOf = row.printed(", iconResId=")
    // Its lambda is made right after, by the adapter among many others.
    val fills = view.method.code.drop(view.at)
    val called = fills.take(fills.indexOfFirst { it.opcode == Opcode.RETURN_VOID }.coerceAtLeast(0)).mapNotNull { it.made }.map { classOf(it) }.flatMap { it.methods }
        .filter { it.name == "invoke" && it.implementation != null }.flatMap { it.code }.mapNotNull { it.call }
        .filter { it.parameterTypes.firstOrNull()?.toString() == row.type && it.name != "<init>" }.distinct()
        .theOnly("composable of a sidebar row")
    val whole = classOf(called.definingClass).method("composable of a sidebar row") {
        it.name == called.name && it.parameters1 == called.parameterTypes.map(Any::toString)
    }
    val parts = whole.code.filter { it.call?.name == "<init>" && it.call?.parameterTypes?.map(Any::toString) == listOf(row.type, "I") }
        .mapNotNull { it.call?.definingClass }.distinct().theOnly("parts of a sidebar row")
    val part = classOf(parts).method("composable of a part of it") { it.name == "invoke" && it.implementation != null }
    val says = listOf(whole, part)
    val text = says.map { it.code.lookup(textOf, "I", STRING).value.call!! }.distinct().theOnly("way to look up a text")
    val painter = part.code.lookup(iconOf, "II", null).value.call!!
    val raster = classOf(painter.definingClass).method("way to load a picture") {
        it.name == painter.name && it.parameters1 == painter.parameterTypes.map(Any::toString)
    }.code.mapNotNull { it.call }.filter { it.name == "<init>" }
    val image = raster.filter { it.parameterTypes.map(Any::toString) == listOf(BITMAP) }.distinct().theOnly("picture of a bitmap")
    val imagePainter = raster.filter { it.parameterTypes.map(Any::toString) == listOf(image.definingClass) }.distinct()
        .theOnly("painter of a picture")
    return ComposedRow(view, says, part, textOf, iconOf, text, painter, image, imagePainter)
}

/** The field that toString prints after [label]. */
private fun ClassDef.printed(label: String): FieldReference = toStringCode().dropWhile { it.string != label }
    .firstNotNullOfOrNull { it.field }.orChanged("$label in $type")

/** The registers besides those of the object and the parameters, none of which takes two here. */
private val Method.locals get() = implementation!!.registerCount - parameterTypes.size - 1

private fun Instruction.keeps(list: FieldReference) = opcode == Opcode.IPUT_OBJECT && field == list

/** Where [id] of a row has just been read, and the static call that looks it up, with these numbers and Compose's composer. */
private fun List<Instruction>.lookup(id: FieldReference, numbers: String, returns: String?): IndexedValue<Instruction> = withIndex().filter { (at, it) ->
    val call = it.call
    val types = call?.parameterTypes?.map(Any::toString).orEmpty()
    it.opcode == Opcode.INVOKE_STATIC && at > 0 && this[at - 1].field == id && types.size == numbers.length + 1 &&
        types.count { type -> type == "I" } == numbers.length && (returns == null || call?.returnType == returns) &&
        getOrNull(at + 1)?.opcode == Opcode.MOVE_RESULT_OBJECT
}.theOnly("look up of a sidebar row")

/** Our row above Reddit's: one of its own kind. */
context(_: BytecodePatchContext)
internal fun addSidebarRow(sidebar: Sidebar) {
    fillSidebarStubs(sidebar)
    // Reddit finds a tapped row by its place in this list, so ours has to be in it. Once more after it's kept:
    // rows that other patches put on top before that stay below ours, whichever patch comes first.
    mutable(sidebar.lists).apply {
        val at = instructions.withIndex().filter { it.value.keeps(sidebar.list) }.map { it.index }.last()
        val keep = getInstruction<TwoRegisterInstruction>(at)
        addInstructions(
            at + 1,
            """
                invoke-static/range { v${keep.registerA} .. v${keep.registerA} }, $ROW->add($LIST)$LIST
                move-result-object v${keep.registerA}
                iput-object v${keep.registerA}, v${keep.registerB}, ${sidebar.list}
            """,
        )
    }
    mutable(sidebar.taps).apply {
        addInstructionsWithLabels(
            0,
            """
                move-object/from16 v0, p0
                iget-object v0, v0, ${sidebar.list}
                move-object/from16 v1, p1
                invoke-virtual { v1 }, ${sidebar.place}
                move-result v1
                invoke-static { v0, v1 }, $ROW->open(${LIST}I)Z
                move-result v0
                if-eqz v0, :reddit
                return-void
            """,
            ExternalLabel("reddit", getInstruction(0)),
        )
    }
    // The composed one first: both may be filled in one method, that one after the other.
    val composed = sidebar.composed
    val views = listOfNotNull(sidebar.fills, composed?.view).sortedByDescending { it.at }
    views.forEach { view ->
        val (first, second) = view.free + ""
        mutable(view.method).apply {
            if (view === sidebar.fills) {
                addInstructionsWithLabels(
                    view.at,
                    """
                        iget-object $first, ${view.holder}, ${view.view}
                        iget-object $second, ${view.holder}, ${classOf(view.view.definingClass).fieldOfType(VIEW)}
                        invoke-static { ${view.row}, $first, $second }, $ROW->fill(${OBJECT}Landroid/widget/TextView;$VIEW)Z
                        move-result $second
                        if-eqz $second, :reddit
                        return-void
                    """,
                    ExternalLabel("reddit", getInstruction(view.at)),
                )
            } else {
                addInstructions(
                    view.at,
                    """
                        iget-object $first, ${view.holder}, ${view.view}
                        invoke-static { ${view.row}, $first }, $ROW->shows($OBJECT$VIEW)Z
                    """,
                )
            }
        }
    }
    if (composed == null) return
    composed.says.forEach { says ->
        mutable(says).apply {
            val (at, call) = instructions.toList().lookup(composed.textOf, "I", STRING)
            val with = call as FiveRegisterInstruction
            replaceInstruction(at, "invoke-static { v${with.registerC}, v${with.registerD} }, $BRIDGE->sidebarText(${OBJECT}I)$STRING")
        }
    }
    mutable(composed.pictures).apply {
        val (at, call) = instructions.toList().lookup(composed.iconOf, "II", null)
        val with = call as FiveRegisterInstruction
        replaceInstruction(
            at,
            "invoke-static { v${with.registerC}, v${with.registerD}, v${with.registerE} }, $BRIDGE->sidebarIcon(II$OBJECT)$OBJECT",
        )
        addInstructions(at + 2, "check-cast v${getInstruction<OneRegisterInstruction>(at + 1).registerA}, ${composed.painter.returnType}")
    }
}

context(_: BytecodePatchContext)
private fun fillSidebarStubs(sidebar: Sidebar) {
    fillStub(
        BRIDGE,
        "newSidebarRow",
        6,
        """
            new-instance v0, ${sidebar.row}
            const/4 v1, 0x0
            move v2, p0
            move v3, p1
            const-wide v4, $ID
            invoke-direct/range { v0 .. v5 }, ${sidebar.row}-><init>(ZIIJ)V
            return-object v0
        """,
    )
    fillStub(
        BRIDGE,
        "closeDrawer",
        1,
        """
            instance-of v0, p0, $DRAWER_LAYOUT
            if-eqz v0, :other
            check-cast p0, $DRAWER_LAYOUT
            const v0, 0x800003
            invoke-virtual { p0, v0 }, ${sidebar.close}
            const/4 v0, 0x1
            :other
            return v0
        """,
    )
    val composed = sidebar.composed ?: return
    fillStub(
        BRIDGE,
        "sidebarText",
        1,
        """
            invoke-static { p1 }, $ROW->text(I)$STRING
            move-result-object v0
            if-nez v0, :ours
            check-cast p0, ${composed.text.parameterTypes[0]}
            invoke-static { p0, p1 }, ${composed.text}
            move-result-object v0
            :ours
            return-object v0
        """,
    )
    // Reddit's is always looked up: Compose counts on the same calls each time.
    fillStub(
        BRIDGE,
        "sidebarIcon",
        3,
        """
            check-cast p2, ${composed.painter.parameterTypes[2]}
            invoke-static { p0, p1, p2 }, ${composed.painter}
            move-result-object v0
            invoke-static { p0 }, $ROW->icon(I)$BITMAP
            move-result-object v1
            if-eqz v1, :reddit
            new-instance v2, ${composed.image.definingClass}
            invoke-direct { v2, v1 }, ${composed.image}
            new-instance v0, ${composed.imagePainter.definingClass}
            invoke-direct { v0, v2 }, ${composed.imagePainter}
            :reddit
            return-object v0
        """,
    )
}
