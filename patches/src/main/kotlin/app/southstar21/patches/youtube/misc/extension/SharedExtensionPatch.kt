package app.southstar21.patches.youtube.misc.extension

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.southstar21.patches.youtube.shared.MainActivityOnCreateFingerprint
import app.southstar21.patches.youtube.shared.MainActivityWindowFocusFingerprint
import app.southstar21.patches.youtube.shared.SettingsStartActivityFingerprint
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

internal const val YOUTUBE_HOOKS_CLASS = "Lapp/southstar21/extension/youtube/YouTubeHooks;"

/** The intent of the menu's row. The extension takes it before YouTube starts it (see YouTubeHooks). */
private const val OPEN_MENU_ACTION = "app.southstar21.youtube.OPEN_MENU"

private const val ROW_ICON = "southstar21_settings_icon"

/**
 * The menu's row at the top of YouTube's settings, both the current screen and the older one: a plain row of
 * YouTube's own. The older screen's rows have no icons, and YouTube 21.40.166 doesn't have that screen any more.
 *
 * Morphe Patches put theirs at the top in their `finalize`, after anything here. The negative order keeps
 * ours above it: rows without an order of their own count up from 0.
 */
private val youTubeSettingsRowPatch = resourcePatch {
    execute {
        get("res/drawable/$ROW_ICON.xml").writeText(SETTINGS_ICON)
        mapOf(
            "res/xml/settings_fragment_cairo.xml" to true,
            "res/xml/settings_fragment.xml" to false,
        ).filter { (path, isCurrent) -> isCurrent || get(path).exists() }.forEach { (path, hasIcons) ->
            document(path).use { document ->
                val screen = document.documentElement
                val row = document.createElement("Preference").apply {
                    setAttribute("android:key", "southstar21_patches")
                    setAttribute("android:title", "southstar21 Patches")
                    setAttribute("android:persistent", "false")
                    setAttribute("android:order", "-1")
                    if (hasIcons) {
                        setAttribute("android:icon", "@drawable/$ROW_ICON")
                        setAttribute("android:layout", "@layout/preference_with_icon")
                    }
                    setAttribute("app:iconSpaceReserved", hasIcons.toString())
                }
                row.appendChild(
                    document.createElement("intent").apply { setAttribute("android:action", OPEN_MENU_ACTION) },
                )
                screen.insertBefore(row, screen.firstChild)
            }
        }
    }
}

/**
 * Bundles the YouTube extension (extensions/youtube) into the app, calls its shared hooks and adds
 * the menu's row to YouTube's settings. Every YouTube patch depends on this.
 */
val youTubeSharedExtensionPatch = bytecodePatch {
    // Morphe Patches ship an extensions/youtube.mpe of their own (see extensions/youtube/build.gradle.kts).
    extendWith("extensions/southstar21-youtube.mpe")

    dependsOn(youTubeSettingsRowPatch)

    execute {
        MainActivityOnCreateFingerprint.method.addInstruction(
            0,
            "invoke-static/range { p0 .. p0 }, $YOUTUBE_HOOKS_CLASS->onMainActivityCreate(Landroid/app/Activity;)V",
        )
        MainActivityWindowFocusFingerprint.method.addInstruction(
            0,
            "invoke-static/range { p0 .. p0 }, " +
                "$YOUTUBE_HOOKS_CLASS->onMainActivityWindowFocusChanged(Landroid/app/Activity;)V",
        )
        SettingsStartActivityFingerprint.method.addInstructionsWithLabels(
            0,
            """
                invoke-static/range { p0 .. p1 }, $YOUTUBE_HOOKS_CLASS->onSettingsStartActivity(Landroid/app/Activity;Landroid/content/Intent;)Landroid/content/Intent;
                move-result-object p1
                if-nez p1, :start
                return-void
                :start
                nop
            """,
        )
    }
}

/**
 * Stops the build when Morphe Patches' MicroG support isn't part of it. Google Play services turn
 * a YouTube with another signature away, and YouTube then closes itself right after it opened: it
 * only runs with MicroG in their place, which that patch sets up.
 *
 * Called from every named YouTube patch's `finalize`, which runs after every patch of the run, from
 * every source. (Not from the shared patch: Morphe Manager only stops the build when a patch the
 * user selected fails, and nobody selects a dependency.)
 *
 * That patch adds a call to its checkGmsCore(Activity) at the start of MainActivity.onCreate, and
 * PatchLab's own patch for it one whose name ends the same. Morphe's extension classes alone prove
 * nothing: Morphe Patches add them whenever any of its patches is used.
 */
context(patchContext: BytecodePatchContext)
internal fun requireMicroGSupport() {
    val hasMicroGSupport = MainActivityOnCreateFingerprint.method.instructions.any { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        reference != null && reference.name.endsWith("checkGmsCore") &&
            reference.parameterTypes.map { it.toString() } == listOf("Landroid/app/Activity;")
    }
    if (!hasMicroGSupport) {
        throw PatchException(
            "MicroG support is missing, and YouTube closes itself without it. In Morphe Manager, turn on " +
                "Expert mode, add Morphe Patches and select their MicroG support patch too. " +
                "(If it isn't offered there, your Morphe Patches don't support this YouTube version: update them, or patch " +
                "a version they support.)",
        )
    }
}
