package app.southstar21.patches.instagram.layout.liquidglass

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

internal const val EXTENSION_CLASS =
    "Lapp/southstar21/extension/instagram/liquidglass/LiquidGlassNavBarPatch;"

internal object BlurRadiusFingerprint : Fingerprint(
    definingClass = EXTENSION_CLASS,
    name = "blurRadiusDp",
    returnType = "I",
)

internal object RefractionStrengthFingerprint : Fingerprint(
    definingClass = EXTENSION_CLASS,
    name = "refractionPercent",
    returnType = "I",
)

internal object ExtendContentFingerprint : Fingerprint(
    definingClass = EXTENSION_CLASS,
    name = "extendContentBehindBar",
    returnType = "Z",
)

/**
 * The video player's "play in a SurfaceView" check (IgGrootPlayer, `public final ()Z`): true when
 * Instagram's config picks SurfaceView playback, unless the video's container enforces a
 * TextureView. It's the only method calling the container's `getEnforceTextureView()`, a name
 * that survives obfuscation.
 */
internal object UseSurfaceViewFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "Z",
    parameters = listOf(),
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? MethodReference)
                ?.name == "getEnforceTextureView"
        } == true
    },
)

/**
 * Making the view of the screen with a held message's reactions and actions (MessageActionsFragment).
 * The class is the only fragment that names the argument its view model is under.
 */
internal object MessageActionsOnViewCreatedFingerprint : Fingerprint(
    name = "onViewCreated",
    returnType = "V",
    parameters = listOf("Landroid/view/View;", "Landroid/os/Bundle;"),
    classFingerprint = Fingerprint(
        name = "onCreate",
        returnType = "V",
        parameters = listOf("Landroid/os/Bundle;"),
        strings = listOf("MESSAGE_ACTIONS_VIEW_MODEL_KEY"),
    ),
)

/**
 * Instagram's small pop-up menu (IgdsContextMenu), a PopupWindow of its own: found by the name its
 * helper logs a failed show under. Every menu is shown by one of the class's overrides of
 * PopupWindow's methods, whose names can't be obfuscated.
 */
internal object ContextMenuFingerprint : Fingerprint(
    returnType = "V",
    strings = listOf("IgdsContextMenu_BadTokenException"),
)

internal val CONTEXT_MENU_SHOWS = setOf("showAsDropDown", "showAtLocation")

/** A static `(View, int)V` call: Instagram's helper that sets a view's bottom margin. */
internal fun MethodReference.isMarginSetter() = returnType == "V" && parameterTypes.map { it.toString() } == listOf("Landroid/view/View;", "I")

/**
 * Instagram's back stack listener that puts the margin above the navigation bar back on its main
 * containers (the center coordinator and a few others), at every fragment change: `(II)V`, the
 * second the navigation bar's height. It finds each container with the activity's findViewById,
 * reads the top fragment's view, and passes each container with the margin to the same static
 * `(View, int)V` helper.
 */
internal object NavigationGapFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf("I", "I"),
    custom = { method, _ ->
        val instructions = method.implementation?.instructions?.toList() ?: emptyList()
        val calls = instructions.mapNotNull { (it as? ReferenceInstruction)?.reference as? MethodReference }
        calls.any { it.definingClass == "Landroid/app/Activity;" && it.name == "findViewById" } &&
            instructions.any { instruction ->
                ((instruction as? ReferenceInstruction)?.reference as? FieldReference)
                    ?.let { it.definingClass == "Landroidx/fragment/app/Fragment;" && it.name == "mView" } == true
            } &&
            calls.filter { it.isMarginSetter() }
                .groupingBy { it.definingClass + "->" + it.name }
                .eachCount().values.any { it >= 3 }
    },
)

/** The id `tab_bar_scroll_behavior`, set by the patch before [TabBarScrollBehaviorFingerprint] is matched. */
internal var tabBarScrollBehaviorId = -1L

/**
 * Instagram's lookup of its own scroll behavior for the tab bar, which some accounts get from the
 * server: scrolling collapses the bar down to the selected tab, at the left. A static
 * `(Activity, boolean)` method that finds the tab bar and returns the behavior kept in its
 * `tab_bar_scroll_behavior` tag, making one when the boolean says so. Every caller handles none.
 */
internal object TabBarScrollBehaviorFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("Landroid/app/Activity;", "Z"),
    custom = { method, _ ->
        AccessFlags.STATIC.isSet(method.accessFlags) && tabBarScrollBehaviorId != -1L &&
            method.implementation?.instructions?.any {
                (it as? WideLiteralInstruction)?.wideLiteral == tabBarScrollBehaviorId
            } == true
    },
)

/** From these widths in dp a screen is medium, and expanded. */
private val WIDE_FROM = listOf(600L, 840L)

private fun Method.isWideCheck(parameters: List<String>) = AccessFlags.STATIC.isSet(accessFlags) && returnType == "Z" &&
    parameterTypes.map { it.toString() } == parameters &&
    implementation?.instructions?.mapNotNull { (it as? WideLiteralInstruction)?.wideLiteral }?.containsAll(WIDE_FROM) == true

/**
 * Instagram's `isWide(int widthDp)`, which its tab bar, its pages and its players all ask. A wide
 * screen has the tabs at the side. Its class has two more, see [wideChecks].
 */
internal object WideScreenFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf("I"),
    custom = { method, classDef ->
        method.isWideCheck(listOf("I")) && classDef.methods.any { it.isWideCheck(listOf("F", "I", "I")) }
    },
)

/** Every check for a wide screen in that class: by the width, by the density and the size in pixels, and by both sides in dp. */
internal fun wideChecks(classDef: ClassDef) = classDef.methods.filter { method ->
    method.isWideCheck(listOf("I")) || method.isWideCheck(listOf("F", "I", "I")) ||
        (
            AccessFlags.STATIC.isSet(method.accessFlags) && method.returnType == "Z" &&
                method.parameterTypes.map { it.toString() } == listOf("I", "I")
            )
}
