package app.southstar21.patches.youtubemusic.layout.library

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.southstar21.patches.youtubemusic.misc.extension.markYouTubeMusicPatchIncluded
import app.southstar21.patches.youtubemusic.misc.extension.requireGmsCoreSupport
import app.southstar21.patches.youtubemusic.misc.extension.youTubeMusicSharedExtensionPatch
import app.southstar21.patches.youtubemusic.shared.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val EXTENSION_CLASS =
    "Lapp/southstar21/extension/youtubemusic/library/LibraryTweaksPatch;"

/**
 * LocalSearchUtils' check for searching your downloads: a server setting (read by the method it
 * calls first), and being signed in.
 */
internal object LocalSearchEnabledFingerprint : Fingerprint(
    returnType = "Z",
    parameters = listOf(),
    custom = { method, classDef ->
        method.name != "<clinit>" && classDef.methods.any { other ->
            other.name == "<clinit>" && other.implementation?.instructions?.any {
                ((it as? ReferenceInstruction)?.reference)?.toString() ==
                    "com/google/android/apps/youtube/music/search/LocalSearchUtils"
            } == true
        }
    },
)

@Suppress("unused")
val youTubeMusicLibraryTweaksPatch = bytecodePatch(
    name = "Library tweaks",
    description = "Adds a Downloads tab to search, to find songs, albums and playlists among your downloads, " +
        "offline too. It can be switched off in the southstar21 Patches menu in the top bar. " +
        "Requires Morphe Patches with GmsCore support, applied together in Expert mode.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(youTubeMusicSharedExtensionPatch)

    execute {
        // The server setting behind searching downloads. YouTube Music checks it for the search
        // tab and for indexing the downloads, so the extension answers it for both.
        val setting = LocalSearchEnabledFingerprint.method.instructions.firstNotNullOfOrNull {
            ((it as? ReferenceInstruction)?.reference as? MethodReference)
                ?.takeIf { reference -> it.opcode == Opcode.INVOKE_VIRTUAL && reference.returnType == "Z" }
        } ?: throw PatchException("Couldn't find the downloads search setting")
        mutableClassDefBy(setting.definingClass).methods.single {
            it.name == setting.name && it.parameterTypes.isEmpty() && it.returnType == "Z"
        }.apply {
            instructions.withIndex().filter { it.value.opcode == Opcode.RETURN }.map { it.index }
                .reversed().forEach { index ->
                    val register = (instructions[index] as OneRegisterInstruction).registerA
                    addInstructions(
                        index,
                        """
                            invoke-static { v$register }, $EXTENSION_CLASS->searchDownloads(Z)Z
                            move-result v$register
                        """,
                    )
                }
        }

        markYouTubeMusicPatchIncluded(EXTENSION_CLASS)
    }

    // Stops the build without Morphe Patches' GmsCore support (see requireGmsCoreSupport).
    finalize {
        requireGmsCoreSupport()
    }
}
