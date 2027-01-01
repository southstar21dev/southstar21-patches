package app.southstar21.patches.instagram.layout.liquidglass

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resource.resourceId
import app.southstar21.patches.instagram.misc.extension.sharedExtensionPatch
import app.southstar21.patches.instagram.misc.tabs.tabListHookPatch
import app.southstar21.patches.instagram.shared.ApplicationCreateFingerprint
import app.southstar21.patches.instagram.shared.ClipsViewerFragmentOnViewCreatedFingerprint
import app.southstar21.patches.instagram.shared.Constants.COMPATIBILITY_INSTAGRAM
import app.southstar21.util.markExtensionIncluded
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val PATCH_NAME = "Liquid Glass navigation bar"

@Suppress("unused")
val liquidGlassNavBarPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Turns the bottom tab bar into a floating bar: a plain Solid pill, the default on a fresh " +
        "install, or an iOS 26 style Liquid Glass pill with live background blur and edge refraction, " +
        "picked in the settings. " +
        "Refraction needs Android 13+, blur needs Android 12+, older versions get a tinted pill.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)

    // The tab list too: with Search on its own at the bar's end, its page comes last.
    dependsOn(sharedExtensionPatch, tabListHookPatch)

    val blurRadius by intOption(
        key = "blurRadius",
        default = 4,
        values = mapOf(
            "Clear" to 2,
            "Default" to 4,
            "Frosted" to 16,
        ),
        title = "Blur radius",
        description = "Blur applied to content behind the bar, in dp. " +
            "Sets where the in-app setting starts; a value changed in the app stays.",
        required = true,
    ) { it!! in 0..40 }

    val refractionStrength by intOption(
        key = "refractionStrength",
        default = 60,
        values = mapOf(
            "Off" to 0,
            "Subtle" to 30,
            "Default" to 60,
            "Strong" to 100,
        ),
        title = "Refraction",
        description = "How strongly the glass edge bends the content behind it, from 0 to 100. " +
            "Sets where the in-app setting starts; a value changed in the app stays.",
        required = true,
    ) { it!! in 0..100 }

    val extendContent by booleanOption(
        key = "extendContentBehindBar",
        default = true,
        title = "Content behind bar",
        description = "Lets feeds scroll underneath the bar so there is something to see through the glass. " +
            "Turn off if the last item of a list ends up hidden. " +
            "Sets where the in-app setting starts; a value changed in the app stays.",
        required = true,
    )

    execute {
        BlurRadiusFingerprint.method.addInstructions(
            0,
            """
                const/16 v0, $blurRadius
                return v0
            """,
        )

        RefractionStrengthFingerprint.method.addInstructions(
            0,
            """
                const/16 v0, $refractionStrength
                return v0
            """,
        )

        ExtendContentFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, ${if (extendContent == true) 1 else 0}
                return v0
            """,
        )

        // Feed videos play in SurfaceViews, separate layers the glass can't record: over a
        // video the bar couldn't blur. Every answer of the player's SurfaceView check goes
        // through the extension, which can pick Instagram's own TextureView path instead.
        // Optional: if a build reshapes the player, the glass still patches, just without this.
        optionalHook(PATCH_NAME, "SurfaceView check") { UseSurfaceViewFingerprint.method }?.apply {
            val returns = instructions.withIndex()
                .filter { it.value.opcode == Opcode.RETURN }
                .map { it.index }
            check(returns.isNotEmpty()) { "$name returns nothing" }
            returns.asReversed().forEach { index ->
                val register = (instructions[index] as OneRegisterInstruction).registerA
                replaceInstruction(index, "invoke-static { v$register }, $EXTENSION_CLASS->useSurfaceView(Z)Z")
                addInstructions(
                    index + 1,
                    """
                        move-result v$register
                        return v$register
                    """,
                )
            }
        }

        // Each Reels viewer (the tab's, or one opened from a post, a profile or Explore) reports
        // its view as it's made, so the Reels full screen finds an opened reel without searching
        // the screen while the bar is away. Optional too: without it only the Reels tab fills.
        val viewerCreated = ClipsViewerFragmentOnViewCreatedFingerprint
        optionalHook(PATCH_NAME, "Reels viewer created") { viewerCreated.method }?.addInstructions(
            0,
            "invoke-static/range { p1 .. p1 }, $EXTENSION_CLASS->onReelsViewerCreated(Landroid/view/View;)V",
        )

        // A held message's reactions and actions are a screen of their own over the chat, which can
        // blur the chat behind it. Optional: without it nothing blurs.
        optionalHook(PATCH_NAME, "held message") { MessageActionsOnViewCreatedFingerprint.method }?.addInstructions(
            0,
            "invoke-static/range { p0 .. p1 }, " +
                "$EXTENSION_CLASS->onMessageActions(Ljava/lang/Object;Landroid/view/View;)V",
        )

        // The small menus that pop up are windows of their own. Each is handed to the extension as
        // it's about to show, with the view it opens beside. Optional: without it they stay plain.
        optionalHook(PATCH_NAME, "pop-up menus") {
            ContextMenuFingerprint.classDef.methods
                .filter { it.name in CONTEXT_MENU_SHOWS && it.parameterTypes.firstOrNull()?.toString() == "Landroid/view/View;" }
                .also { check(it.any { show -> show.name == "showAtLocation" }) { "the menu isn't a PopupWindow" } }
        }?.forEach { show ->
            show.addInstructions(
                0,
                "invoke-static/range { p0 .. p1 }, " +
                    "$EXTENSION_CLASS->onMenuOpening(Landroid/widget/PopupWindow;Landroid/view/View;)V",
            )
        }

        // Chats open in an activity of their own, which a notification, or Android bringing
        // Instagram back, can start without the main one ever coming up. Optional: without it
        // those are only watched once the main activity has shown, as before.
        optionalHook(PATCH_NAME, "chats from the start") { ApplicationCreateFingerprint.method }?.addInstructions(
            0,
            "invoke-static/range { p0 .. p0 }, $EXTENSION_CLASS->onApplicationCreated(Landroid/app/Application;)V",
        )

        // Instagram gives short reels no seek bar, or one hidden until you hold the reel, going by
        // a server setting. Its reads go through the extension, which can keep a bar under every
        // reel. Optional: without it Instagram decides, as before.
        optionalHook(PATCH_NAME, "seek bar on every reel") {
            hookSeekBarReads(SEEK_KEY_LOADS)
        }

        // Instagram puts the margin above the navigation bar back on its main containers at
        // every fragment change (the comments opening, a sheet closing). A full screen reel has
        // taken that margin: each one set goes through the extension, which keeps the taken one
        // at 0, so the reel isn't laid out again. Optional: without it the margin is taken back
        // after Instagram sets it, as before. Instagram passes the same register to the next
        // containers (and to a call that isn't a margin setter), so it gets Instagram's margin
        // back right after each call.
        optionalHook(PATCH_NAME, "navigation gap") { NavigationGapFingerprint.method }?.apply {
            val calls = instructions.withIndex().filter { (_, instruction) ->
                instruction.opcode == Opcode.INVOKE_STATIC &&
                    ((instruction as ReferenceInstruction).reference as MethodReference).isMarginSetter()
            }.map { it.index }
            calls.asReversed().forEach { index ->
                val call = instructions[index] as FiveRegisterInstruction
                addInstructions(
                    index + 1,
                    """
                        invoke-static { }, $EXTENSION_CLASS->navigationGapMargin()I
                        move-result v${call.registerD}
                    """,
                )
                addInstructions(
                    index,
                    """
                        invoke-static { v${call.registerC}, v${call.registerD} }, $EXTENSION_CLASS->navigationGap(Landroid/view/View;I)I
                        move-result v${call.registerD}
                    """,
                )
            }
        }

        // Some accounts get Instagram's own scroll behavior for the tab bar from the server: it
        // collapses the bar to the selected tab, at the left. Under the floating bar that dragged
        // ours off to the side while it shrank. While the floating bar is on, Instagram's lookup
        // finds no behavior, which every caller already handles. Optional: without it the bar
        // works as before on every other account.
        optionalHook(PATCH_NAME, "Instagram's tab bar scroll behavior") {
            tabBarScrollBehaviorId = resourceId(ResourceType.ID, "tab_bar_scroll_behavior")
            TabBarScrollBehaviorFingerprint.method
        }?.addInstructionsWithLabels(
            0,
            """
                invoke-static { }, $EXTENSION_CLASS->instagramTabBarScrolls()Z
                move-result v0
                if-nez v0, :instagram_scrolls
                const/4 v0, 0x0
                return-object v0
                :instagram_scrolls
                nop
            """,
        )

        // A tablet or an unfolded phone gets Instagram's tabs at the side, and no bar at the bottom
        // for ours to take the place of. Its checks for a wide screen can answer no, which gives it
        // its phone layout. Optional: without it Instagram decides, as before.
        optionalHook(PATCH_NAME, "wide screens") { WideScreenFingerprint.classDef }?.let { screens ->
            val checks = wideChecks(screens)
            check(checks.size == 3) { "${checks.size} checks for a wide screen instead of 3" }
            screens.methods.filter { method -> checks.any { it.name == method.name && it.parameterTypes == method.parameterTypes } }
                .forEach { check ->
                    check.addInstructionsWithLabels(
                        0,
                        """
                            invoke-static { }, $EXTENSION_CLASS->phoneLayout()Z
                            move-result v0
                            if-eqz v0, :instagram_decides
                            const/4 v0, 0x0
                            return v0
                            :instagram_decides
                            nop
                        """,
                    )
                }
        }

        markExtensionIncluded(EXTENSION_CLASS)
    }
}
