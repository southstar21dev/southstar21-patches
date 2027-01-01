package app.southstar21.patches.youtubemusic.misc.playback

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.southstar21.patches.youtubemusic.misc.extension.youTubeMusicSharedExtensionPatch
import app.southstar21.util.extensionMethod
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference

private const val EXTENSION_CLASS = "Lapp/southstar21/extension/youtubemusic/player/AudioQuality;"

/**
 * The formats the player turns to, as it tells Stats for nerds: the audio's goes to the extension, with
 * bridges to its song and its message. For the patches that show the playing song's audio quality.
 */
internal val audioQualityPatch = bytecodePatch {
    dependsOn(youTubeMusicSharedExtensionPatch, playingSongPatch)

    execute {
        optionalHook("Playback", "audio quality") {
            val event = mutableClassDefBy(FormatChangeFingerprint.originalClassDef.type)
            // The constructor the others end in: every event is made through it.
            val constructor = event.methods.filter { it.name == "<init>" }.maxBy { it.parameterTypes.size }
            val format = constructor.parameterTypes[1].toString()
            if (constructor.parameterTypes[0].toString() != format || constructor.parameterTypes[2].toString() != format) {
                throw PatchException("Couldn't find the player's formats")
            }
            val formatClass = classDefBy(format)
            // A format is made from the server's message and its video's id, which it keeps.
            val made = formatClass.methods.singleOrNull { method ->
                method.name == "<init>" && method.parameterTypes.size > 2 &&
                    method.parameterTypes[0].startsWith("L") && method.parameterTypes[1].toString() == "Ljava/lang/String;"
            } ?: throw PatchException("Couldn't find where a format is made")
            val message = made.parameterTypes[0].toString()
            val messageField = formatClass.instanceFields.singleOrNull { it.type == message }
                ?: throw PatchException("Couldn't find a format's message")
            val idRegister = made.implementation!!.registerCount -
                made.parameterTypes.size - made.parameterTypes.count { it.toString() == "J" || it.toString() == "D" } + 1
            val idField = made.implementation!!.instructions.firstNotNullOfOrNull { instruction ->
                ((instruction as? ReferenceInstruction)?.reference as? FieldReference)?.takeIf {
                    instruction.opcode == Opcode.IPUT_OBJECT && it.type == "Ljava/lang/String;" &&
                        (instruction as TwoRegisterInstruction).registerA == idRegister
                }
            } ?: throw PatchException("Couldn't find a format's video id")

            constructor.addInstructions(
                0,
                "invoke-static/range { p2 .. p2 }, $EXTENSION_CLASS->playing(Ljava/lang/Object;)V",
            )
            extensionMethod(EXTENSION_CLASS, "song", "Ljava/lang/String;", listOf("Ljava/lang/Object;")).method.addInstructions(
                0,
                """
                    check-cast p0, $format
                    iget-object p0, p0, $idField
                    return-object p0
                """,
            )
            extensionMethod(EXTENSION_CLASS, "message", "[B", listOf("Ljava/lang/Object;")).method.addInstructions(
                0,
                """
                    check-cast p0, $format
                    iget-object p0, p0, $messageField
                    invoke-interface { p0 }, Lcom/google/protobuf/MessageLite;->toByteArray()[B
                    move-result-object p0
                    return-object p0
                """,
            )
        }
    }
}
