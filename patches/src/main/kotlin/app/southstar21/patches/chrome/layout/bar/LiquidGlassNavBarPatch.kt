package app.southstar21.patches.chrome.layout.bar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.southstar21.patches.chrome.shared.Constants.COMPATIBILITY_CHROME
import app.southstar21.patches.chrome.shared.call
import app.southstar21.patches.chrome.shared.classOf
import app.southstar21.patches.chrome.shared.classWithString
import app.southstar21.patches.chrome.shared.code
import app.southstar21.patches.chrome.shared.fillStub
import app.southstar21.patches.chrome.shared.has
import app.southstar21.patches.chrome.shared.isStatic
import app.southstar21.patches.chrome.shared.method
import app.southstar21.patches.chrome.shared.mutable
import app.southstar21.patches.chrome.shared.orChanged
import app.southstar21.patches.chrome.shared.parameters1
import app.southstar21.patches.chrome.shared.string
import app.southstar21.patches.chrome.shared.takes
import app.southstar21.patches.chrome.shared.theOnly
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val PATCH_NAME = "Liquid Glass navigation bar"
internal const val HOOKS = "Lapp/southstar21/extension/chrome/ChromeHooks;"
internal const val BRIDGE = "Lapp/southstar21/extension/chrome/Bridge;"

private const val BROWSER = "Lorg/chromium/chrome/browser/ChromeTabbedActivity;"
private const val PAGES = "Lorg/chromium/chrome/browser/compositor/CompositorViewHolder;"
private const val SETTINGS = "Lorg/chromium/chrome/browser/settings/MainSettings;"
private const val TAB = "Lorg/chromium/chrome/browser/tab/Tab;"
private const val BUNDLE = "Landroid/os/Bundle;"

@Suppress("unused")
val chromeLiquidGlassNavBarPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Adds a floating bar at the bottom with Back, Forward, New tab, Tabs and Menu, as Liquid Glass or " +
        "Solid. The address bar stays where you have it. Hold Menu, or open southstar21 Patches in Chrome's " +
        "settings, to change it. Chrome is part of the system on most phones, so patch it together with Morphe's " +
        "Clone app to install it next to the original.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_CHROME)
    extendWith("extensions/chrome.mpe")

    execute {
        // Everything is looked up before anything is changed.
        val controls = findBottomControls()
        val command = findCommand()
        val back = command.asksTabBefore("MobileMenuBack")
        val forward = command.asksTabBefore("MobileMenuForward")
        val openTab = findOpenTab()
        val resume = classOf(BROWSER).method("onResume") { it.name == "onResume" && it.takes() }
        val touch = classOf(PAGES).method("dispatchTouchEvent") { it.name == "dispatchTouchEvent" && it.takes(MOTION) }

        val strip = findGestureStrip(controls)
        val web = findWebPages()

        hookBottomControls(controls)
        hookGestureStrip(controls, strip)
        hookWebPages(web)
        fillStub(
            BRIDGE,
            "tab",
            0,
            """
                check-cast p0, ${openTab.definingClass}
                invoke-virtual { p0 }, ${openTab.definingClass}->${openTab.name}()$TAB
                move-result-object p0
                return-object p0
            """,
        )
        mapOf("isIncognito" to "isIncognito", "isNativePage" to "isNativePage", "canGoBack" to back, "canGoForward" to forward)
            .forEach { (stub, theirs) ->
                fillStub(
                    BRIDGE,
                    stub,
                    0,
                    """
                        check-cast p0, $TAB
                        invoke-interface { p0 }, $TAB->$theirs()Z
                        move-result p0
                        return p0
                    """,
                )
            }
        // As a tap in Chrome's menu, with nothing more to say about it.
        fillStub(
            BRIDGE,
            "command",
            3,
            """
                const/4 v0, 0x1
                const/4 v1, 0x0
                check-cast p0, ${command.definingClass}
                invoke-virtual { p0, p1, v0, v1, v1 }, ${command.definingClass}->${command.name}(${command.parameters1.joinToString("")})Z
                move-result v0
                return v0
            """,
        )
        mutable(resume).addInstructions(0, "invoke-static/range { p0 .. p0 }, $HOOKS->onResume(Landroid/app/Activity;)V")
        mutable(touch).addInstructions(
            0,
            "invoke-static/range { p0 .. p1 }, $HOOKS->onPageTouch(Landroid/view/View;$MOTION)V",
        )

        // Without one of these the bar works all the same.
        optionalHook(PATCH_NAME, "row in the settings") {
            val made = classOf(SETTINGS).method("page with its views") { it.takes("Landroid/view/View;", BUNDLE) && it.returnType == "V" }
            mutable(made).addInstructions(0, "invoke-static/range { p1 .. p1 }, $HOOKS->onSettingsPage(Landroid/view/View;)V")
        }
        optionalHook(PATCH_NAME, "Chrome's own bottom bar") { hookOwnBar() }
        // Without this one it's opaque over web pages, on phones where Chrome draws them in layers.
        optionalHook(PATCH_NAME, "pages in one layer") { hookSwitches() }
    }
}

/** Chrome's application reads the switches it starts with from a file, in debug builds, and hands them on. */
context(_: BytecodePatchContext)
private fun hookSwitches() {
    val switches = classOf("Lorg/chromium/base/CommandLine;").method("switches at the start") { it.isStatic && it.takes(LINES) && it.returnType == "V" }
    val start = classWithString("chrome-command-line") { it.methods.any(Method::isStart) }.method("start of the application", Method::isStart)
    val attached = start.code.indexOfFirst { it.opcode.name.startsWith("invoke-super") && it.call?.name == "attachBaseContext" }
    // It is its own context from there on, and not always still in p0.
    val application = (start.code.getOrNull(attached) as? FiveRegisterInstruction).orChanged("the application's context").registerC
    mutable(switches).addInstructions(
        0,
        """
            invoke-static/range { p0 .. p0 }, $HOOKS->switches($LINES)$LINES
            move-result-object p0
        """,
    )
    mutable(start).addInstructions(attached + 1, "invoke-static/range { v$application .. v$application }, $HOOKS->onStart(Landroid/content/Context;)V")
}

private const val LINES = "[Ljava/lang/String;"

private fun Method.isStart() = name == "attachBaseContext" && takes("Landroid/content/Context;") && code.any { it.string == "chrome-command-line" }

private const val MOTION = "Landroid/view/MotionEvent;"

/** What Chrome's menu and its keyboard shortcuts go through: an item's id, whether it was the menu, and more. */
context(_: BytecodePatchContext)
private fun findCommand(): Method {
    var type: String? = BROWSER
    while (type != null) {
        val owner = classOf(type)
        owner.methods.filter { it.isCommand() && it.code.any { line -> line.string == "MobileMenuForward" } }.let {
            if (it.isNotEmpty()) return it.theOnly("menu command in $type")
        }
        type = owner.superclass?.takeUnless { it.startsWith("Landroid") }
    }
    return null.orChanged("the menu's commands")
}

private fun Method.isCommand() = !isStatic && returnType == "Z" && parameterTypes.size == 4 && parameters1.take(3) == listOf("I", "Z", BUNDLE) && parameters1[3].startsWith("L")

/** The last yes or no question to the tab before the menu item is counted under [counted]: whether it can do that. */
private fun Method.asksTabBefore(counted: String): String {
    val at = code.indexOfFirst { it.string == counted }
    return code.take(at.coerceAtLeast(0)).takeLast(12).mapNotNull { it.call }.lastOrNull { it.definingClass == TAB && it.has("Z") }?.name
        .orChanged("the tab's answer before $counted")
}

/** The browser window's open tab: its only method that gives a tab and asks for nothing. */
context(_: BytecodePatchContext)
private fun findOpenTab(): Method {
    val found = mutableListOf<Method>()
    var type: String? = BROWSER
    while (type != null) {
        val owner = classOf(type)
        found += owner.methods.filter { !it.isStatic && it.takes() && it.returnType == TAB }
        type = owner.superclass?.takeUnless { it.startsWith("Landroid") }
    }
    return found.distinctBy { it.name }.theOnly("open tab")
}

/**
 * Google can switch on a bottom bar of its own from its servers. It would stand in the same place, so it stays
 * away while ours is on: the switch is the question the class's other ones about the same window begin with.
 */
context(_: BytecodePatchContext)
private fun hookOwnBar() {
    fun Method.isQuestion() = isStatic && returnType == "Z" && takes("Landroid/content/Context;")
    val owner = classWithString("Android.BottomBar.DefaultPinState.Transition") { it.methods.any(Method::isQuestion) }
    val asked = owner.methods.filter { it.isQuestion() }.flatMap { method ->
        method.code.mapNotNull { it.call }.filter { it.definingClass == owner.type && it.has("Z", "Landroid/content/Context;") }.map { it.name }
    }
    val switch = asked.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key.orChanged("the switch of Chrome's own bottom bar")
    mutable(owner.method("switch of Chrome's own bottom bar") { it.isQuestion() && it.name == switch }).apply {
        // It has one register, which holds the context until the answer: read first, answered at the end.
        instructions.withIndex().filter { it.value.opcode == Opcode.RETURN }.map { it.index }.reversed().forEach { at ->
            val answer = (instructions[at] as OneRegisterInstruction).registerA
            // In the return's place, which jumps may lead to.
            replaceInstruction(at, "invoke-static/range { v$answer .. v$answer }, $HOOKS->ownBar(Z)Z")
            addInstructions(
                at + 1,
                """
                    move-result v$answer
                    return v$answer
                """,
            )
        }
        addInstructions(0, "invoke-static/range { p0 .. p0 }, $HOOKS->beforeOwnBar(Landroid/content/Context;)V")
    }
}
