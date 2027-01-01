package app.southstar21.patches.reddit.layout.navbar

import app.morphe.patcher.patch.BytecodePatchContext
import app.southstar21.patches.reddit.misc.extension.MAIN_ACTIVITY
import app.southstar21.patches.reddit.shared.FUNCTION0
import app.southstar21.patches.reddit.shared.FUNCTION2
import app.southstar21.patches.reddit.shared.call
import app.southstar21.patches.reddit.shared.classOf
import app.southstar21.patches.reddit.shared.classWithString
import app.southstar21.patches.reddit.shared.code
import app.southstar21.patches.reddit.shared.field
import app.southstar21.patches.reddit.shared.fieldOfType
import app.southstar21.patches.reddit.shared.hasString
import app.southstar21.patches.reddit.shared.isAdded
import app.southstar21.patches.reddit.shared.isStatic
import app.southstar21.patches.reddit.shared.made
import app.southstar21.patches.reddit.shared.makes
import app.southstar21.patches.reddit.shared.method
import app.southstar21.patches.reddit.shared.orChanged
import app.southstar21.patches.reddit.shared.parameters1
import app.southstar21.patches.reddit.shared.string
import app.southstar21.patches.reddit.shared.takes
import app.southstar21.patches.reddit.shared.theOnly
import app.southstar21.patches.reddit.shared.toStringCode
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Field
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

internal const val BOTTOM_NAV_SCREEN = "Lcom/reddit/launch/bottomnav/BottomNavScreen;"
private const val BOTTOM_NAV_TAB = "Lcom/reddit/launch/bottomnav/BottomNavTab;"
private const val BAR_FUNCTIONS = "Lcom/reddit/widget/bottomnav/"
private const val FEED_FUNCTIONS = "Lcom/reddit/feeds/ui/composables/feed/"
private const val NAV_STACK = "Lcom/reddit/navstack/"
private const val STRING = "Ljava/lang/String;"
private const val LIST = "Ljava/util/List;"
private const val CONTENT = "Landroidx/compose/runtime/internal/a;"

/** 50 dp, the height of Reddit's bar, which its pages have written out. */
private const val BAR_DP = 0x42480000

/** Reddit's bar and what belongs to it. */
internal class RedditBar(
    /** Composes the bar at the bottom. Its second parameter is the modifier. */
    val bar: Method,
    /** Composes one of its buttons. */
    val item: Method,
    val modifier: String,
    /** The bar that slides away on scrolling, in a box with a background of its own. */
    val sliding: Method,
    /** Told how much of the bar shows while a page scrolls. */
    val shown: Method,
    val badge: Method,
    /** The places where pages keep the bar's height free. The bar's own stays: nobody sees that, and Morphe Patches change it. */
    val heights: List<Method>,
    /** Whether Reddit has a rail at the side in place of the bar, in a wide window. */
    val sideRail: Method,
)

context(patchContext: BytecodePatchContext)
internal fun findRedditBar(): RedditBar {
    val screen = classOf(BOTTOM_NAV_SCREEN)
    // The screen's own parts, which compose the bar, are classes of their own.
    val parts = screen.methods.filter { it.implementation != null }
        .flatMap { method -> method.code.mapNotNull { it.made } }.distinct()
        .mapNotNull(patchContext::classDefByOrNull)
    val isBar = { of: MethodReference ->
        val types = of.parameterTypes.map(Any::toString)
        of.definingClass.startsWith(BAR_FUNCTIONS) && of.returnType == "V" && types.size == 6 && types[2] == "F" && types[5] == "I"
    }
    val composesBar = parts.flatMap { it.methods }
        .filter { method -> method.implementation != null && method.code.any { it.call?.let(isBar) == true } }
        .theOnly("place that composes the bar")
    val called = composesBar.code.mapNotNull { it.call }.filter(isBar).theOnly("bar")
    val functions = classOf(called.definingClass)
    val bar = functions.method("bar") { it.isStatic && isBar(it) }
    val item = functions.method("button of the bar") {
        val types = it.parameters1
        it.isStatic && types.size == 14 && types[1] == FUNCTION0 && types[2] == STRING && types[3] == "Z" &&
            types[5] == FUNCTION0 && types[8] == FUNCTION2 && types[9] == FUNCTION2
    }
    val modifier = bar.parameters1[1]
    val stack = findStack(screen)
    val own = screen.methods.filter { it.implementation != null }
    val sliding = (own.filter { it.parameters1.firstOrNull() == modifier } + own.boxesOutside(modifier)).filter { method ->
        method.code.any { it.isBackground(modifier) } &&
            // The whole screen has a background too. That one makes the stack.
            method.code.none { it.opcode.writesField && it.field?.type == stack.type }
    }.theOnly("sliding bar")
    // Newer versions ask one function for the whole height, their own bar's too: what they put over the bar stands on that.
    val ownHeight = own.filter { it.isStatic && it.returnType == "F" && it.heightAt().isNotEmpty() }
    if (ownHeight.size > 1) null.orChanged("the height of the bar")
    return RedditBar(
        bar = bar,
        item = item,
        modifier = modifier,
        sliding = sliding,
        shown = screen.method("listener for how much of the bar shows") { it.takes("F") && it.returnType == "V" },
        badge = screen.method("setter for a badge") {
            val types = it.parameters1
            types.size == 2 && types[0] == BOTTOM_NAV_TAB && types[1].startsWith("L") && it.returnType == "V"
        },
        heights = findFeedPaddings() + findPagePadding(findPlaces(screen)) + ownHeight,
        sideRail = findSideRail(screen, parts),
    )
}

/** The bar's box in newer versions, a function next to the screen: what tapping behind it does, then its modifiers. */
context(patchContext: BytecodePatchContext)
private fun List<Method>.boxesOutside(modifier: String): List<Method> = flatMap { it.code }.mapNotNull { it.call }
    .filter { call ->
        call.definingClass.startsWith("Lcom/reddit/launch/bottomnav/") && call.returnType == "V" &&
            call.parameterTypes.map(Any::toString).let { it.firstOrNull() == FUNCTION0 && it.count { type -> type == modifier } == 2 }
    }
    .distinct().mapNotNull { call ->
        patchContext.classDefByOrNull(call.definingClass)?.methods?.firstOrNull {
            it.isStatic && it.implementation != null && it.name == call.name && it.parameters1 == call.parameterTypes.map(Any::toString)
        }
    }

/** The stack of pages in the screen: the one of its fields that can say which pages are open. */
context(_: BytecodePatchContext)
private fun findStack(screen: ClassDef): Field {
    val entries = classWithString("NavStack(mainEntries: ").type
    return screen.instanceFields.filter { it.type.startsWith(NAV_STACK) }
        .filter { field -> classOf(field.type).methods.any { it.returnType == entries && it.parameterTypes.isEmpty() && !it.isStatic } }
        .theOnly("stack of pages")
}

/** Where the screen puts each page over or above the bar: an object of its own is told the page and its content. */
context(patchContext: BytecodePatchContext)
internal fun findPlaces(screen: ClassDef): Method {
    val entry = classWithString("NavEntry(").type
    return screen.instanceFields.map { it.type }.distinct().filter { it.startsWith("L") }
        .mapNotNull(patchContext::classDefByOrNull).flatMap { it.methods }
        .filter { it.implementation != null && it.returnType == "V" && it.parameters1.take(2) == listOf(entry, CONTENT) }
        .theOnly("place of the pages")
}

/** Where the bar's height is kept free under a page. Newer versions leave that to a function the [places] call, some in a lambda. */
context(patchContext: BytecodePatchContext)
private fun findPagePadding(places: Method): Method {
    if (places.heightAt().isNotEmpty()) return places
    val inside = places.code.mapNotNull { it.made }.distinct().mapNotNull(patchContext::classDefByOrNull)
        .flatMap { it.methods }.filter { it.implementation != null }
    return (inside + places).flatMap { it.code }.mapNotNull { it.call }
        .filter { it.returnType == "V" && CONTENT in it.parameterTypes.map(Any::toString) }.distinct()
        .mapNotNull { call ->
            patchContext.classDefByOrNull(call.definingClass)?.methods?.firstOrNull {
                it.isStatic && it.name == call.name && it.parameters1 == call.parameterTypes.map(Any::toString)
            }
        }
        .filter { it.heightAt().isNotEmpty() }.theOnly("padding under the pages")
}

/** The switch Reddit asks for the rail, for the pages' margins beside it and for the menu button that moves into it. */
context(_: BytecodePatchContext)
private fun findSideRail(screen: ClassDef, parts: List<ClassDef>): Method {
    val kept = screen.instanceFields.map { it.type }.toSet()
    val partsCode = parts.flatMap { it.methods }.filter { it.implementation != null }
    fun List<Method>.asks() = flatMap { it.code }.filter { it.opcode == Opcode.INVOKE_VIRTUAL }.mapNotNull { it.call }
        .filter { it.definingClass in kept && it.returnType == "Z" && it.parameterTypes.isEmpty() }.distinct()
    // Kotlin says by name what it misses. That's in the parts themselves, or in newer versions in the screen's getter.
    val named = "adaptiveLayoutsFeatures"
    val switches = (
        partsCode.filter { it.hasString(named) }.asks().map { it.definingClass } +
            screen.methods.filter { it.implementation != null && it.returnType in kept && it.hasString(named) }.map { it.returnType }
        ).distinct().theOnly("switches for wide windows")
    val asked = partsCode.asks().filter { it.definingClass == switches }.theOnly("switch for the rail")
    return classOf(asked.definingClass).method("switch for the rail") { it.name == asked.name && it.parameterTypes.isEmpty() }
}

/** A color drawn behind something: the modifier, the color, the shape. */
internal fun Instruction.isBackground(modifier: String): Boolean {
    val call = call ?: return false
    val types = call.parameterTypes.map(Any::toString)
    return opcode == Opcode.INVOKE_STATIC && call.returnType == modifier && types.size == 3 && types[0] == modifier && types[1] == "J"
}

/** Where this method has the bar's height written out. */
internal fun Method.heightAt(): List<Int> = if (implementation == null) {
    emptyList()
} else {
    code.withIndex().filter { (it.value as? NarrowLiteralInstruction)?.narrowLiteral == BAR_DP }.map { it.index }
}

/** The feeds go on behind the bar and end that much higher. */
context(patchContext: BytecodePatchContext)
private fun findFeedPaddings(): List<Method> {
    val found = mutableListOf<Method>()
    patchContext.classDefForEach { classDef ->
        if (!classDef.type.startsWith("Lcom/reddit/") || classDef.type.startsWith(FEED_FUNCTIONS)) return@classDefForEach
        for (method in classDef.methods) {
            if (method.implementation == null) continue
            val code = method.code
            if (code.any { it.opcode == Opcode.INVOKE_STATIC_RANGE && it.call?.definingClass?.startsWith(FEED_FUNCTIONS) == true } &&
                method.heightAt().isNotEmpty()
            ) {
                found += method
            }
        }
    }
    // Home, Following, Latest, News, Popular, Games, interests and the lists of older pages.
    if (found.size < 6) null.orChanged("the room under the feeds (${found.size} found)")
    return found
}

/** Which pages are open: a stack in the main activity, and one in the screen with the bar. */
internal class Pages(
    val inActivity: Field,
    val inScreen: Field,
    val entries: Method,
    val main: FieldReference,
    val overlays: FieldReference,
    val entry: String,
    val screen: Field,
)

context(_: BytecodePatchContext)
internal fun findPages(): Pages {
    val inScreen = findStack(classOf(BOTTOM_NAV_SCREEN))
    val entries = classWithString("NavStack(mainEntries: ")
    val lists = entries.toStringCode().filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.field }.filter { it.type == LIST }
    if (lists.size != 2) null.orChanged("the two lists of pages")
    val entry = classWithString("NavEntry(")
    return Pages(
        inActivity = classOf(MAIN_ACTIVITY).fieldOfType(inScreen.type),
        inScreen = inScreen,
        entries = classOf(inScreen.type).method("pages") { it.returnType == entries.type && it.parameterTypes.isEmpty() && !it.isStatic },
        main = lists[0],
        overlays = lists[1],
        entry = entry.type,
        screen = entry.instanceFields.filter { it.type.startsWith(NAV_STACK) }.theOnly("screen of a page"),
    )
}

/** A badge's number or dot. */
internal class Badges(val count: String, val number: Field, val dot: FieldReference)

context(_: BytecodePatchContext)
internal fun findBadges(bar: RedditBar): Badges {
    val code = bar.badge.code
    val count = code.filter { it.opcode == Opcode.INSTANCE_OF }.map { (it as ReferenceInstruction).reference.toString() }
        .filterNot { it.startsWith("Lapp/") }.theOnly("badge with a number")
    // Compared with first the one for no badge, then the dot. Each is the only one of its class, or both are of one.
    val fixed = code.filter { it.opcode == Opcode.SGET_OBJECT }.mapNotNull { it.field }.filter { it.type == it.definingClass }
    val kind = classOf(count).superclass
    if (fixed.size != 2 || fixed.any { classOf(it.type).superclass != kind }) null.orChanged("the badges without a number")
    return Badges(count, classOf(count).fieldOfType("I"), fixed[1])
}

/** The account's picture, and the app's own way to load it. */
internal class Avatar(
    val changed: Method,
    val signedIn: String,
    val userPicture: FieldReference,
    val snoovatar: FieldReference,
    val with: Method,
    val load: Method,
    val into: Method,
)

context(patchContext: BytecodePatchContext)
internal fun findAvatar(): Avatar {
    // Another class that prints the same has no pictures.
    val signedIn = classWithString("LoggedIn(username=") { it.toStringCode().any { code -> code.string == ", snoovatarUrl=" } }
    val state = signedIn.interfaces.map { it.toString() }.theOnly("state of the account")
    val setters = mutableListOf<Method>()
    patchContext.classDefForEach { classDef ->
        classDef.methods.filterTo(setters) { !it.isStatic && !it.isAdded && it.implementation != null && it.takes(state) && it.returnType == "V" }
    }
    val texts = signedIn.toStringCode().filter { it.opcode == Opcode.IGET_OBJECT }.mapNotNull { it.field }.filter { it.type == STRING }
    if (texts.size != 3) null.orChanged("the pictures of an account")
    val glide = classOf("Lcom/bumptech/glide/a;")
    val with = glide.methods.filter { it.isStatic && it.takes("Landroid/content/Context;") && it.returnType != glide.type }
        .filter { method -> classOf(method.returnType).methods.any { it.takes(STRING) && it.returnType.startsWith("L") } }
        .theOnly("way to start loading a picture")
    val load = classOf(with.returnType).method("load") { it.takes(STRING) && it.returnType.startsWith("L") }
    return Avatar(
        changed = setters.theOnly("setter of the account"),
        signedIn = signedIn.type,
        snoovatar = texts[1],
        userPicture = texts[2],
        with = with,
        load = load,
        into = classOf(load.returnType).method("into") { it.takes("Landroid/widget/ImageView;") },
    )
}

/** The name in what the bar's list holds: of all that Reddit makes from a tab, what has only a name and content. */
context(patchContext: BytecodePatchContext)
internal fun findTabInList(): Field {
    val tab = classWithString("BottomNavTabUiModel(tab=")
    val makers = classOf(BOTTOM_NAV_SCREEN).methods.filter { it.implementation != null }
        .flatMap { method -> method.code.mapNotNull { it.call } }
        .filter { it.parameterTypes.firstOrNull()?.toString() == tab.type && it.returnType.startsWith("L") }
        .map { it.returnType }.distinct()
        .mapNotNull(patchContext::classDefByOrNull)
        .filter { made -> made.instanceFields.map { it.type }.sorted() == listOf(CONTENT, STRING) }
    return makers.theOnly("tab in the bar's list").fieldOfType(STRING)
}

/** What a tap on one of Reddit's own tabs runs, which knows the tab. */
context(patchContext: BytecodePatchContext)
internal fun findClick(tab: String): ClassDef {
    val found = mutableListOf<ClassDef>()
    patchContext.classDefForEach { classDef ->
        if (classDef.type.startsWith("Lcom/reddit/launch/bottomnav/") && classDef.interfaces.map { it.toString() } == listOf(FUNCTION0)) {
            val fields = classDef.instanceFields.map { it.type }
            if (fields.count { it == tab } == 1 && fields.count { it == BOTTOM_NAV_SCREEN } == 1) found += classDef
        }
    }
    return found.theOnly("tap on a tab")
}

/** What newer versions put around that, with the tab in one of its fields of any type: it makes the [click] when tapped. */
context(patchContext: BytecodePatchContext)
internal fun findClickMaker(click: String): ClassDef? {
    val found = mutableListOf<ClassDef>()
    patchContext.classDefForEach { classDef ->
        if (FUNCTION0 !in classDef.interfaces.map { it.toString() }) return@classDefForEach
        if (classDef.methods.any { it.name == "invoke" && it.makes(click) }) found += classDef
    }
    return if (found.isEmpty()) null else found.theOnly("tap around that on a tab")
}
