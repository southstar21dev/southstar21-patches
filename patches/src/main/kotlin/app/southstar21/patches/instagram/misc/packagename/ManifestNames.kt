package app.southstar21.patches.instagram.misc.packagename

import app.morphe.patcher.patch.PatchException
import org.w3c.dom.Document
import org.w3c.dom.Element

internal const val INSTAGRAM = "com.instagram.android"
private const val APP_NAME = "southstar21_app_name"
private const val CONTENT = "content://"

private val PACKAGE = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")
private val COMPONENTS = setOf("application", "activity", "activity-alias", "service", "receiver", "provider")
private val CLASS_ATTRIBUTES = listOf("name", "targetActivity", "parentActivityName", "backupAgent", "appComponentFactory")

/** Android takes names of up to 223 characters. Room is left for what goes in front of the providers' names. */
internal fun isPackageName(name: String?) = name != null && name.length <= 100 && name != INSTAGRAM && PACKAGE.matches(name)

/** Written into the app's texts, so nothing that would mean something there. */
internal fun isAppName(name: String?) = name != null && name.isNotBlank() && name.length <= 30 && name.none { it in "<>&\"'\\@?%" || it.isISOControl() }

/** [name] moved from Instagram's package to [to]. One that isn't under the package gets [to] in front of it. */
private fun movedName(name: String, to: String) = if (name == INSTAGRAM || name.startsWith("$INSTAGRAM.")) to + name.removePrefix(INSTAGRAM) else "$to.$name"

/** The names only one installed app may have: what the app calls its providers and its permissions. */
internal class ManifestNames(private val authorities: Set<String>, private val permissions: Set<String>) {
    /** [string] as the moved app has it, or null when it names nothing that moves. */
    fun moved(string: String, to: String): String? {
        if (string in authorities || string in permissions) return movedName(string, to)
        if (!string.startsWith(CONTENT)) return null
        val rest = string.removePrefix(CONTENT)
        val authority = rest.substringBefore('/')
        return if (authority in authorities) CONTENT + movedName(authority, to) + rest.removePrefix(authority) else null
    }

    fun isPermission(name: String) = name in permissions

    /**
     * The package another patch has moved the providers to, going by the app's [strings], or null. HushGram and Piko
     * both put it in front of their names, with a dot or a line between.
     */
    fun movedElsewhere(strings: Set<String>): String? {
        val found = mutableMapOf<String, MutableSet<String>>()
        (strings - authorities).forEach { string ->
            val authority = authorities.firstOrNull { string.endsWith(it) } ?: return@forEach
            val front = string.removeSuffix(authority)
            if (front.last() in "._" && isPackageName(front.dropLast(1))) found.getOrPut(front.dropLast(1)) { mutableSetOf() } += authority
        }
        // One alone could be another app's.
        return found.maxByOrNull { it.value.size }?.takeIf { it.value.size >= 3 }?.key
    }
}

private val Element.elements: List<Element>
    get() = getElementsByTagName("*").let { all -> (0 until all.length).map { all.item(it) as Element } }

private fun Element.android(name: String): String = getAttribute("android:$name")

private fun Element.move(name: String, to: String) = setAttribute("android:$name", movedName(android(name), to))

/** Providers the app has itself, not the ones it asks other apps for. */
private fun Element.providers(): List<Element> = elements.filter { it.tagName == "provider" && (it.parentNode as? Element)?.tagName == "application" }

private fun Element.authorities(): List<String> = android("authorities").split(';').map { it.trim() }.filter { it.isNotEmpty() }

internal fun packageOf(document: Document): String = document.documentElement.getAttribute("package")

internal fun manifestNames(document: Document): ManifestNames {
    val manifest = document.documentElement
    if (manifest.getAttribute("package") != INSTAGRAM) {
        throw PatchException("The app's package is ${manifest.getAttribute("package")}, not $INSTAGRAM")
    }
    val authorities = manifest.providers().flatMap { it.authorities() }.toSet()
    if (authorities.isEmpty()) throw PatchException("The app has no providers")
    // One that starts with a dot follows the package by itself.
    val permissions = manifest.elements.filter { it.tagName == "permission" }.map { it.android("name") }
        .filter { !it.startsWith(".") }.toSet()
    return ManifestNames(authorities, permissions)
}

internal fun addAppName(strings: Document, name: String) {
    strings.documentElement.appendChild(
        strings.createElement("string").apply {
            setAttribute("name", APP_NAME)
            setAttribute("translatable", "false")
            textContent = name
        },
    )
}

/** Moves everything in the manifest that has to be this app's alone to the package [to]. */
internal fun moveManifest(document: Document, to: String) {
    val names = manifestNames(document)
    val manifest = document.documentElement
    val label = manifest.elements.single { it.tagName == "application" }.android("label")

    // Before the package changes: a class named with a dot in front is under the package.
    manifest.elements.filter { it.tagName in COMPONENTS }.forEach { element ->
        CLASS_ATTRIBUTES.filter { element.android(it).startsWith(".") }.forEach {
            element.setAttribute("android:$it", INSTAGRAM + element.android(it))
        }
    }
    manifest.setAttribute("package", to)

    manifest.providers().forEach { provider ->
        provider.setAttribute("android:authorities", provider.authorities().joinToString(";") { movedName(it, to) })
    }
    manifest.elements.forEach { element ->
        listOf("permission", "readPermission", "writePermission").filter { names.isPermission(element.android(it)) }
            .forEach { element.move(it, to) }
        when (element.tagName) {
            "permission", "uses-permission", "uses-permission-sdk-23" ->
                if (names.isPermission(element.android("name"))) element.move("name", to)

            // Google's push messages carry the package as their category.
            "category" -> if (element.android("name") == INSTAGRAM) element.move("name", to)

            // Where a browser tab the app opened comes back to.
            "data" -> if (element.android("host") == "cct.$INSTAGRAM") element.setAttribute("android:host", "cct.$to")
        }
        // Screens of two apps with the same task name would open in each other's window.
        if (element.android("taskAffinity").isNotEmpty()) element.move("taskAffinity", to)
        if (label.isNotEmpty() && element.android("label") == label) element.setAttribute("android:label", "@string/$APP_NAME")
    }
}
