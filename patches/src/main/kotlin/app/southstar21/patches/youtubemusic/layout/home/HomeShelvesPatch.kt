package app.southstar21.patches.youtubemusic.layout.home

import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.smali.ExternalLabel
import app.southstar21.patches.youtubemusic.misc.extension.markYouTubeMusicPatchIncluded
import app.southstar21.patches.youtubemusic.misc.extension.requireGmsCoreSupport
import app.southstar21.patches.youtubemusic.misc.extension.youTubeMusicSharedExtensionPatch
import app.southstar21.patches.youtubemusic.shared.Constants.COMPATIBILITY_YOUTUBE_MUSIC
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

private const val EXTENSION_CLASS =
    "Lapp/southstar21/extension/youtubemusic/home/HomeShelvesPatch;"

@Suppress("unused")
val youTubeMusicHomeShelvesPatch = bytecodePatch(
    name = "Hide Home shelves",
    description = "Hides the Home shelves you pick by their title, like Forgotten favorites or Music videos " +
        "for you, the speed dial if you like, and Premium's smart downloads prompts. Pick them in the southstar21 " +
        "Patches menu in the top bar. " +
        "Requires Morphe Patches with GmsCore support, applied together in Expert mode.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_YOUTUBE_MUSIC)

    dependsOn(youTubeMusicSharedExtensionPatch)

    execute {
        val emptyBuilder = EmptyComponentBuilderFingerprint.method
        val emptyField = classDefBy(emptyBuilder.returnType).fields.singleOrNull()
            ?: throw PatchException("Couldn't find the empty component")
        val encode = ElementEncodeFingerprint.method

        // Each component YouTube Music builds from its server data, once built: the extension
        // sees its path (from the conversion context) and, when it may hide it or wants its
        // title, its data. A component it hides is swapped for an empty one. YouTube Music's
        // own code still runs in full, so nothing it keeps track of goes missing. The method
        // keeps its one return, where Morphe's Litho filter hooks it too.
        ComponentCreateFingerprint.method.apply {
            val returnIndex = instructions.indexOfLast { it.opcode == Opcode.RETURN_OBJECT }
            if (returnIndex < 0) throw PatchException("Couldn't find where components are returned")
            val returned = (instructions[returnIndex] as OneRegisterInstruction).registerA
            val (context, buffer) = (0..15).filter { it != returned }.take(2)
            val setEmpty = if (returned < 16) {
                "iget-object v$returned, v$buffer, $emptyField"
            } else {
                "iget-object v$buffer, v$buffer, $emptyField\nmove-object/from16 v$returned, v$buffer"
            }
            addInstructionsWithLabels(
                returnIndex,
                """
                    move-object/from16 v$context, p2
                    invoke-static { v$context }, $EXTENSION_CLASS->mayHide(Ljava/lang/Object;)Z
                    move-result v$buffer
                    if-eqz v$buffer, :keep

                    move-object/from16 v$buffer, p3
                    instance-of v$context, v$buffer, ${encode.definingClass}
                    if-eqz v$context, :no_data
                    check-cast v$buffer, ${encode.definingClass}
                    invoke-virtual { v$buffer }, $encode
                    move-result-object v$buffer
                    goto :check
                    :no_data
                    const/4 v$buffer, 0x0
                    :check
                    move-object/from16 v$context, p2
                    invoke-static { v$context, v$buffer }, $EXTENSION_CLASS->hide(Ljava/lang/Object;[B)Z
                    move-result v$buffer
                    if-eqz v$buffer, :keep

                    move-object/from16 v$buffer, p1
                    invoke-static { v$buffer }, $emptyBuilder
                    move-result-object v$buffer
                    $setEmpty
                """,
                ExternalLabel("keep", instructions[returnIndex]),
            )
        }

        markYouTubeMusicPatchIncluded(EXTENSION_CLASS)
    }

    // Stops the build without Morphe Patches' GmsCore support (see requireGmsCoreSupport).
    finalize {
        requireGmsCoreSupport()
    }
}
