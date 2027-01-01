package app.southstar21.patches.chrome.layout.bar

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.southstar21.patches.chrome.shared.call
import app.southstar21.patches.chrome.shared.classOf
import app.southstar21.patches.chrome.shared.code
import app.southstar21.patches.chrome.shared.fillStub
import app.southstar21.patches.chrome.shared.method
import app.southstar21.patches.chrome.shared.mutable
import app.southstar21.patches.chrome.shared.takes
import app.southstar21.patches.chrome.shared.theOnly
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val SCROLLING = "Lorg/chromium/content/browser/GestureListenerManagerImpl;"
private const val WEB = "Lorg/chromium/content/browser/webcontents/WebContentsImpl;"
private const val WEB_CONTENTS = "Lorg/chromium/content_public/browser/WebContents;"
private const val TAB = "Lorg/chromium/chrome/browser/tab/Tab;"
private const val ADDRESS = "Lorg/chromium/url/GURL;"
private const val RECT = "Landroid/graphics/Rect;"
private const val MAP = "Ljava/util/HashMap;"

/** What Chrome knows of a web page's size and scrolling, and tells it about the screen's edges. */
internal class WebPages(
    val size: Method,
    val scroll: Method,
    /** Which page the two above are about. */
    val page: String,
    /** How often each listener wants to hear of the scrolling, and what works out the most of them. */
    val wishes: String,
    val ask: Method,
    val safeArea: Method,
    val address: String,
)

context(_: BytecodePatchContext)
internal fun findWebPages(): WebPages {
    val scrolling = classOf(SCROLLING)
    // Both are called from the native side, by name.
    val size = scrolling.method("page size") { it.name == "updateScrollInfo" && it.takes(*Array(10) { "F" }, "Z") }
    val scroll = scrolling.method("page scroll") { it.name == "onRootScrollOffsetChanged" && it.takes("F", "F") }
    val page = scrolling.instanceFields.filter { it.type == WEB }.theOnly("page of the scroll listeners")
    val wishes = scrolling.instanceFields.filter { it.type == MAP }.theOnly("wishes of the scroll listeners")
    val ask = scrolling.method("question for the most frequent wish") { method ->
        method.takes() && method.returnType == "Z" && method.code.any { it.call?.definingClass == "Ljava/util/Collections;" }
    }
    // Two methods take a rectangle. This one passes its top on first, as CSS has the order.
    val safeArea = classOf(WEB).method("safe area of a page") { method ->
        method.takes(RECT) && method.returnType == "V" &&
            method.code.mapNotNull { (it as? ReferenceInstruction)?.reference as? FieldReference }.firstOrNull { it.definingClass == RECT }?.name == "top"
    }
    classOf(TAB).method("web page of a tab") { it.name == "getWebContents" && it.takes() && it.returnType == WEB_CONTENTS }
    classOf(TAB).method("address of a tab") { it.name == "getUrl" && it.takes() && it.returnType == ADDRESS }
    val address = classOf(ADDRESS).instanceFields.filter { it.type == "Ljava/lang/String;" }.theOnly("text of an address")
    return WebPages(size, scroll, page.name, wishes.name, ask, safeArea, address.name)
}

context(_: BytecodePatchContext)
internal fun hookWebPages(web: WebPages) {
    fillStub(
        BRIDGE,
        "web",
        0,
        """
            check-cast p0, $TAB
            invoke-interface { p0 }, $TAB->getWebContents()$WEB_CONTENTS
            move-result-object p0
            return-object p0
        """,
    )
    fillStub(
        BRIDGE,
        "address",
        0,
        """
            check-cast p0, $TAB
            invoke-interface { p0 }, $TAB->getUrl()$ADDRESS
            move-result-object p0
            if-eqz p0, :none
            iget-object p0, p0, $ADDRESS->${web.address}:Ljava/lang/String;
            return-object p0
            :none
            const/4 p0, 0x0
            return-object p0
        """,
    )
    fillStub(
        BRIDGE,
        "webOf",
        0,
        """
            check-cast p0, $SCROLLING
            iget-object p0, p0, $SCROLLING->${web.page}:$WEB
            return-object p0
        """,
    )
    // A wish of nobody in particular, for every step (2), next to those of Chrome's own listeners.
    fillStub(
        BRIDGE,
        "watchScroll",
        3,
        """
            check-cast p0, $SCROLLING
            iget-object v0, p0, $SCROLLING->${web.wishes}:$MAP
            const/4 v1, 0x0
            const/4 v2, 0x2
            invoke-static { v2 }, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
            move-result-object v2
            invoke-virtual { v0, v1, v2 }, $MAP->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
            invoke-virtual { p0 }, $SCROLLING->${web.ask.name}()Z
            return-void
        """,
    )
    fillStub(
        BRIDGE,
        "safeArea",
        0,
        """
            check-cast p0, $WEB
            invoke-virtual { p0, p1 }, $WEB->${web.safeArea.name}($RECT)V
            return-void
        """,
    )
    mutable(web.size).addInstructions(0, "invoke-static/range { p0 .. p11 }, $HOOKS->onScrollInfo(Ljava/lang/Object;FFFFFFFFFFZ)V")
    mutable(web.scroll).addInstructions(0, "invoke-static { p0, p1, p2 }, $HOOKS->onScroll(Ljava/lang/Object;FF)V")
    mutable(web.safeArea).addInstructions(
        0,
        """
            invoke-static { p0, p1 }, $HOOKS->safeArea(Ljava/lang/Object;$RECT)$RECT
            move-result-object p1
        """,
    )
}
