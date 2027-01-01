package app.southstar21.patches.reddit.layout.navbar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.southstar21.patches.reddit.misc.extension.redditSharedExtensionPatch
import app.southstar21.patches.reddit.shared.Constants.COMPATIBILITY_REDDIT
import app.southstar21.patches.reddit.shared.FUNCTION1
import app.southstar21.patches.reddit.shared.OBJECT
import app.southstar21.patches.reddit.shared.call
import app.southstar21.patches.reddit.shared.classOf
import app.southstar21.patches.reddit.shared.classWithString
import app.southstar21.patches.reddit.shared.fieldOfType
import app.southstar21.patches.reddit.shared.fillStub
import app.southstar21.patches.reddit.shared.isStatic
import app.southstar21.patches.reddit.shared.method
import app.southstar21.patches.reddit.shared.mutable
import app.southstar21.patches.reddit.shared.orChanged
import app.southstar21.patches.reddit.shared.parameters1
import app.southstar21.patches.reddit.shared.theOnly
import app.southstar21.util.markExtensionIncluded
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction

private const val PATCH_NAME = "Liquid Glass navigation bar"
private const val HOOKS = "Lapp/southstar21/extension/reddit/bar/BarHooks;"
private const val BRIDGE = "Lapp/southstar21/extension/reddit/Bridge;"
private const val COLOR_AND_SHAPE_SIZE = 9

@Suppress("unused")
val redditNavigationBarPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Reddit's navigation bar as a floating bar: Liquid Glass, Material 3 Expressive or Solid, " +
        "each with a garage to tune it. Set it up under southstar21 Patches in Reddit's settings.",
) {
    compatibleWith(COMPATIBILITY_REDDIT)
    dependsOn(redditSharedExtensionPatch)

    // Once every other patch is done: Morphe Patches change the same bar at places counted in the untouched
    // method, so nothing may be added to it before them. Community brings this patch in early.
    finalize {
        // Everything is looked up before anything is changed.
        val bar = findRedditBar()
        val compose = findComposeParts(bar.modifier)
        val pages = findPages()
        val badges = findBadges(bar)
        val avatar = findAvatar()
        val settings = findSettingsList(bar.modifier)
        val sidebarHelper = findSidebarHelper()
        // Without one of these, that part of Reddit stays as it is. The settings have the card in any case.
        val sidebar = optionalHook(PATCH_NAME, "row in the sidebar") { findSidebar() }
        val top = optionalHook(PATCH_NAME, "pages behind the status bar") { findTopPages(bar.modifier) }
        val ends = optionalHook(PATCH_NAME, "inbox and profile behind the bar") { findPageEnds(bar.modifier) }
        val search = optionalHook(PATCH_NAME, "search beside the bar") { findSearch() }
        val layout = optionalHook(PATCH_NAME, "page beside the bar") { findScreenLayout(bar.modifier) }

        fillComposeStubs(bar, compose)
        fillPageStubs(pages)
        fillTabStubs(bar, badges)
        fillPictureStubs(avatar)

        hookColors(bar)
        hookHeights(bar)
        ends?.let { hookPageEnds(it, bar.modifier) }
        search?.let { hookSearch(it) }
        // The page keeps the room free with a padding, which comes with the hook above.
        if (ends != null) layout?.let { hookScreenLayout(it, bar.modifier) }
        hookSideRail(bar)
        hookSidebarHelper(sidebarHelper)
        mutable(bar.bar).addInstructions(
            0,
            """
                invoke-static/range { p0 .. p1 }, $HOOKS->bar(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object p1
                check-cast p1, ${bar.modifier}
            """,
        )
        mutable(bar.item).addInstructions(0, "invoke-static/range { p0 .. p9 }, $ITEM_HOOK")
        mutable(bar.shown).addInstructions(
            0,
            """
                invoke-static/range { p1 .. p1 }, $HOOKS->shown(F)F
                move-result p1
            """,
        )
        mutable(bar.badge).addInstructions(
            0,
            "invoke-static/range { p1 .. p2 }, $HOOKS->badge(Ljava/lang/Object;Ljava/lang/Object;)V",
        )
        mutable(avatar.changed).addInstructions(0, "invoke-static/range { p1 .. p1 }, $HOOKS->account(Ljava/lang/Object;)V")
        hookScreen()
        addSettingsCard(settings)
        sidebar?.let { addSidebarRow(it) }
        top?.let { raiseTopPages(it, bar.modifier) }
        markExtensionIncluded(HOOKS)
    }
}

private const val ITEM_HOOK = "$HOOKS->item(Ljava/lang/Object;Lkotlin/jvm/functions/Function0;Ljava/lang/String;Z" +
    "Ljava/lang/Object;Lkotlin/jvm/functions/Function0;Ljava/lang/String;Ljava/lang/String;" +
    "Ljava/lang/Object;Ljava/lang/Object;)V"

/** The screen with the bar, once it's made. */
context(_: BytecodePatchContext)
private fun hookScreen() {
    val made = classOf(BOTTOM_NAV_SCREEN).method("constructor from a bundle") {
        it.name == "<init>" && it.parameters1 == listOf("Landroid/os/Bundle;")
    }
    mutable(made).apply {
        instructions.withIndex().filter { it.value.opcode == Opcode.RETURN_VOID }.map { it.index }.reversed().forEach { at ->
            // In the return's place, which jumps may lead to.
            replaceInstruction(at, "invoke-static/range { p0 .. p0 }, $HOOKS->screen(Ljava/lang/Object;)V")
            addInstructions(at + 1, "return-void")
        }
    }
}

/** Our bar has the tabs in a wide window too, so there's no rail beside it. */
context(_: BytecodePatchContext)
private fun hookSideRail(bar: RedditBar) {
    mutable(bar.sideRail).apply {
        instructions.withIndex().filter { it.value.opcode == Opcode.RETURN }.map { it.index }.reversed().forEach { at ->
            val answer = (instructions[at] as OneRegisterInstruction).registerA
            // In the return's place, which jumps may lead to.
            replaceInstruction(at, "invoke-static { v$answer }, $HOOKS->sideRail(Z)Z")
            addInstructions(
                at + 1,
                """
                    move-result v$answer
                    return v$answer
                """,
            )
        }
    }
}

/** The bar's own color tells light from dark, and the box behind it is cleared: pages show there now. */
context(_: BytecodePatchContext)
private fun hookColors(bar: RedditBar) {
    mutable(bar.bar).apply {
        val at = instructions.withIndex().filter { (_, it) ->
            val types = it.call?.parameterTypes?.map(Any::toString).orEmpty()
            it.opcode == Opcode.INVOKE_STATIC_RANGE && types.size == COLOR_AND_SHAPE_SIZE && types[0] == bar.modifier &&
                types[2] == "F" && types[3] == "J"
        }.map { it.index }.theOnly("surface of the bar")
        val color = (instructions[at] as RegisterRangeInstruction).startRegister + 3
        addInstructions(at, "invoke-static/range { v$color .. v${color + 1} }, $HOOKS->seen(J)V")
    }
    mutable(bar.sliding).apply {
        val at = instructions.withIndex().filter { it.value.isBackground(bar.modifier) }.map { it.index }
            .theOnly("background of the sliding bar")
        val draw = instructions[at] as FiveRegisterInstruction
        addInstructions(
            at,
            """
                invoke-static { v${draw.registerD}, v${draw.registerE} }, $HOOKS->behindBar(J)J
                move-result-wide v${draw.registerD}
            """,
        )
    }
}

context(_: BytecodePatchContext)
private fun hookHeights(bar: RedditBar) {
    for (method in bar.heights) {
        mutable(method).apply {
            for (at in heightAt().reversed()) {
                val register = (instructions[at] as OneRegisterInstruction).registerA
                addInstructions(
                    at + 1,
                    """
                        invoke-static/range { v$register .. v$register }, $HOOKS->barDp(F)F
                        move-result v$register
                    """,
                )
            }
        }
    }
}

context(_: BytecodePatchContext)
private fun fillComposeStubs(bar: RedditBar, compose: ComposeParts) {
    val state = compose.newState.returnType
    fillStub(
        BRIDGE,
        "newState",
        1,
        """
            invoke-static { p0 }, ${compose.newState}
            move-result-object v0
            return-object v0
        """,
    )
    fillStub(
        BRIDGE,
        "readState",
        1,
        """
            check-cast p0, $state
            invoke-interface { p0 }, $state->getValue()Ljava/lang/Object;
            move-result-object v0
            return-object v0
        """,
    )
    fillStub(
        BRIDGE,
        "writeState",
        0,
        """
            check-cast p0, $state
            invoke-interface { p0, p1 }, ${compose.setValue}
            return-void
        """,
    )
    fillStub(
        BRIDGE,
        "emptyModifier",
        1,
        """
            sget-object v0, ${compose.emptyModifier}
            return-object v0
        """,
    )
    fillStub(
        BRIDGE,
        "then",
        1,
        """
            check-cast p0, ${bar.modifier}
            check-cast p1, ${bar.modifier}
            invoke-interface { p0, p1 }, ${compose.then}
            move-result-object v0
            return-object v0
        """,
    )
    for ((name, method) in listOf("positioned" to compose.positioned, "layer" to compose.layer)) {
        fillStub(
            BRIDGE,
            name,
            1,
            """
                check-cast p0, ${bar.modifier}
                check-cast p1, $FUNCTION1
                invoke-static { p0, p1 }, $method
                move-result-object v0
                return-object v0
            """,
        )
    }
    for ((name, setter) in listOf("setAlpha" to compose.setAlpha, "setTranslationY" to compose.setTranslationY)) {
        fillStub(
            BRIDGE,
            name,
            0,
            """
                check-cast p0, ${setter.definingClass}
                invoke-virtual { p0, p1 }, $setter
                return-void
            """,
        )
    }
    val coordinates = compose.coordinates
    fillStub(
        BRIDGE,
        "isAttached",
        1,
        """
            check-cast p0, ${coordinates.type}
            invoke-interface { p0 }, ${coordinates.isAttached}
            move-result v0
            return v0
        """,
    )
    fillStub(
        BRIDGE,
        "size",
        2,
        """
            check-cast p0, ${coordinates.type}
            invoke-interface { p0 }, ${coordinates.size}
            move-result-wide v0
            return-wide v0
        """,
    )
    fillStub(
        BRIDGE,
        "toRoot",
        2,
        """
            check-cast p0, ${coordinates.type}
            invoke-interface { p0, p1, p2 }, ${coordinates.toRoot}
            move-result-wide v0
            return-wide v0
        """,
    )
}

context(_: BytecodePatchContext)
private fun fillPageStubs(pages: Pages) {
    for ((name, field) in listOf("stackOfActivity" to pages.inActivity, "stackOfScreen" to pages.inScreen, "screenOf" to pages.screen)) {
        fillStub(
            BRIDGE,
            name,
            1,
            """
                check-cast p0, ${field.definingClass}
                iget-object v0, p0, $field
                return-object v0
            """,
        )
    }
    for ((name, list) in listOf("pages" to pages.main, "overlays" to pages.overlays)) {
        fillStub(
            BRIDGE,
            name,
            1,
            """
                check-cast p0, ${pages.entries.definingClass}
                invoke-virtual { p0 }, ${pages.entries}
                move-result-object v0
                iget-object v0, v0, $list
                return-object v0
            """,
        )
    }
}

context(_: BytecodePatchContext)
private fun fillTabStubs(bar: RedditBar, badges: Badges) {
    fillStub(
        BRIDGE,
        "badge",
        2,
        """
            const/4 v0, 0x0
            instance-of v1, p0, ${badges.count}
            if-eqz v1, :dot
            check-cast p0, ${badges.count}
            iget v0, p0, ${badges.number}
            return v0
            :dot
            sget-object v1, ${badges.dot}
            if-ne p0, v1, :none
            const/4 v0, -0x1
            :none
            return v0
        """,
    )
    // The list holds each tab's name with what composes it; the item itself has the name and whether it's open.
    val item = classOf(bar.item.parameters1[0])
    val inList = findTabInList()
    for ((name, field) in listOf("itemLabel" to item.fieldOfType("Ljava/lang/String;"), "listLabel" to inList)) {
        fillStub(
            BRIDGE,
            name,
            1,
            """
                check-cast p0, ${field.definingClass}
                iget-object v0, p0, $field
                return-object v0
            """,
        )
    }
    // Which tab a click opens, if it's one of Reddit's own.
    val tab = classWithString("BottomNavTabUiModel(tab=")
    val click = findClick(tab.type)
    val which = click.fieldOfType(tab.type)
    val name = tab.fieldOfType(bar.badge.parameters1[0])
    val around = findClickMaker(click.type)
    val fields = around?.instanceFields?.filter { it.type == OBJECT }?.toList().orEmpty()
    if (around != null && fields.isEmpty()) null.orChanged("the tab in a tap on it")
    fillStub(
        BRIDGE,
        "tabOf",
        2,
        """
            const/4 v0, 0x0
            instance-of v1, p0, ${click.type}
            if-eqz v1, :around
            check-cast p0, ${click.type}
            iget-object v0, p0, $which
            iget-object v0, v0, $name
            return-object v0
            :around
        """ + (if (around == null) "" else "instance-of v1, p0, ${around.type}\nif-eqz v1, :other\ncheck-cast p0, ${around.type}\n") +
            fields.withIndex().joinToString("") { (at, field) ->
                """
                    iget-object v0, p0, $field
                    instance-of v1, v0, ${tab.type}
                    if-eqz v1, :next$at
                    check-cast v0, ${tab.type}
                    iget-object v0, v0, $name
                    return-object v0
                    :next$at
                """
            } + """
            const/4 v0, 0x0
            :other
            return-object v0
        """,
    )
    val icon = classWithString("Icon(resourceId=")
    fillStub(
        BRIDGE,
        "iconId",
        2,
        """
            const/4 v0, 0x0
            instance-of v1, p0, ${icon.type}
            if-eqz v1, :other
            check-cast p0, ${icon.type}
            iget v0, p0, ${icon.fieldOfType("I")}
            :other
            return v0
        """,
    )
}

context(_: BytecodePatchContext)
private fun fillPictureStubs(avatar: Avatar) {
    for ((name, field) in listOf("userPicture" to avatar.userPicture, "snoovatar" to avatar.snoovatar)) {
        fillStub(
            BRIDGE,
            name,
            2,
            """
                const/4 v0, 0x0
                instance-of v1, p0, ${avatar.signedIn}
                if-eqz v1, :signedOut
                check-cast p0, ${avatar.signedIn}
                iget-object v0, p0, $field
                :signedOut
                return-object v0
            """,
        )
    }
    if (!avatar.with.isStatic) null.orChanged("the way to load a picture")
    fillStub(
        BRIDGE,
        "load",
        1,
        """
            invoke-static { p0 }, ${avatar.with}
            move-result-object v0
            invoke-virtual { v0, p1 }, ${avatar.load}
            move-result-object v0
            invoke-virtual { v0, p2 }, ${avatar.into}
            return-void
        """,
    )
}
