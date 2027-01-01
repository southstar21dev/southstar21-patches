package app.southstar21.patches.instagram.misc.packagename

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import app.southstar21.patches.instagram.shared.Constants.COMPATIBILITY_INSTAGRAM
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val DEFAULT_PACKAGE = "com.instagram.android.second"
private const val DEFAULT_NAME = "Instagram 2"

/** What the manifest named before anything moved: read first, so a manifest this can't move fails the patch early. */
private var names: ManifestNames? = null

/** The package another patch gave the manifest before this one read it. */
private var taken: String? = null

/** The package and app name to write into the manifest, set once the code has moved. */
private var chosen: Pair<String, String>? = null

private val manifestPatch = resourcePatch {
    execute {
        chosen = null
        document("AndroidManifest.xml").use {
            taken = packageOf(it).takeIf { name -> name != INSTAGRAM }
            names = if (taken == null) manifestNames(it) else null
        }
    }

    // Everything here is done last: other patches find Instagram's code by the names it ships with.
    finalize {
        val (packageName, appName) = chosen ?: return@finalize
        chosen = null
        document("res/values/strings.xml").use { addAppName(it, appName) }
        document("AndroidManifest.xml").use { moveManifest(it, packageName) }
    }
}

@Suppress("unused")
val changePackageNamePatch = bytecodePatch(
    name = "Change package name",
    description = "Installs the patched app next to the original Instagram, as an app of its own with its own login. " +
        "Pick the package name and app name in the options. Notifications while the app is closed, signing in " +
        "through the Facebook app and Instagram links that open the app by themselves can't be promised in such a " +
        "copy, and it doesn't update an Instagram that is already installed. With another developer's patch for the same " +
        "selected too, that one gives the name.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)

    dependsOn(manifestPatch)

    val packageName = stringOption(
        key = "packageName",
        default = DEFAULT_PACKAGE,
        title = "Package name",
        description = "At least two parts with dots between them, each starting with a letter and made of letters, " +
            "digits and underscores. Not Instagram's own.",
        required = true,
    ) { isPackageName(it) }

    val appName = stringOption(
        key = "appName",
        default = DEFAULT_NAME,
        title = "App name",
        description = "The name under the icon, up to 30 characters.",
        required = true,
    ) { isAppName(it) }

    execute {
        if (!isPackageName(packageName.value)) throw PatchException("\"${packageName.value}\" can't be a package name")
        if (!isAppName(appName.value)) throw PatchException("\"${appName.value}\" can't be an app name")
        if (taken == null && names == null) throw PatchException("The manifest wasn't read")
    }

    finalize {
        fun leftAt(name: String) = println("HOOK Change package name/own name: ok (another patch made it $name already, left at that)")
        taken?.let {
            leftAt(it)
            return@finalize
        }
        val moved = names ?: throw PatchException("The manifest wasn't read")
        val to = packageName.value!!

        // Only what is asked of Android changes. What Instagram tells its servers and other apps stays.
        val places = mutableListOf<Triple<String, Method, Map<Int, String>>>()
        classDefForEach { classDef ->
            val ours = classDef.type.startsWith("Lapp/southstar21/")
            classDef.methods.forEach { method ->
                val strings = movedStrings(method, moved, to, ours)
                if (strings.isNotEmpty()) places += Triple(classDef.type, method, strings)
            }
        }
        // Instagram's own uses alone say whether they were found.
        val own = places.filterNot { it.first.startsWith("Lapp/") }.sumOf { (_, _, strings) -> strings.values.count { it == to } }
        val providers = places.sumOf { (_, _, strings) -> strings.values.count { it != to } }
        // Asked even when some are left: two names in one app would be worse than either.
        val all = mutableSetOf<String>()
        classDefForEach { classDef -> classDef.methods.forEach { all += stringsOf(it) } }
        moved.movedElsewhere(all)?.let {
            leftAt(it)
            return@finalize
        }
        if (own == 0 || providers == 0) {
            throw PatchException("Instagram's own uses of its name weren't found ($own of the package, $providers of providers)")
        }

        places.forEach { (type, found, strings) ->
            mutableClassDefBy(type).methods.first {
                it.name == found.name && it.returnType == found.returnType && it.parameterTypes == found.parameterTypes
            }.apply {
                strings.forEach { (index, value) ->
                    val register = (implementation!!.instructions[index] as OneRegisterInstruction).registerA
                    replaceInstruction(index, "const-string v$register, \"$value\"")
                }
            }
        }
        println("HOOK Change package name/own name: ok ($own uses, $providers provider names)")
        chosen = to to appName.value!!
    }
}
