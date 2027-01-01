package app.southstar21.patches.youtubemusic.misc.playback

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import app.southstar21.patches.youtubemusic.layout.player.PlayerStateFingerprint
import app.southstar21.patches.youtubemusic.layout.player.WATCH_WHILE_LAYOUT
import app.southstar21.patches.youtubemusic.misc.extension.youTubeMusicSharedExtensionPatch
import app.southstar21.util.extensionMethod
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val EXTENSION_CLASS = "Lapp/southstar21/extension/youtubemusic/player/ClosePlayer;"
private const val SHEET = "Lcom/google/android/material/bottomsheet/BottomSheetBehavior;"

/**
 * Bridges to the main layout for swiping the mini player away: one that closes the player the way its
 * own sheet does when it's let down, and one that moves the player to a state.
 */
internal val closePlayerPatch = bytecodePatch {
    dependsOn(youTubeMusicSharedExtensionPatch)

    execute {
        optionalHook("Mini player", "close") {
            val request = PlayerStateFingerprint.method
            val state = request.parameterTypes[0].toString()
            fun isHideable(instruction: Instruction) = ((instruction as? ReferenceInstruction)?.reference as? MethodReference)?.let {
                it.definingClass == SHEET && it.returnType == "V" && it.parameterTypes.map { type -> type.toString() } == listOf("Z")
            } == true
            // The one method that lets the player's sheet hide, then moves it to DISMISSED. It also
            // has the mini player brought back right after, so only those two steps are taken from it.
            val steps = mutableClassDefBy(WATCH_WHILE_LAYOUT).methods.single { method ->
                val all = method.takeIf { it.returnType == "V" && it.parameterTypes.isEmpty() }?.implementation?.instructions?.toList().orEmpty()
                val hideable = all.indexOfFirst(::isHideable)
                hideable >= 0 && all.drop(hideable).any {
                    val call = (it as? ReferenceInstruction)?.reference as? MethodReference
                    call?.definingClass == WATCH_WHILE_LAYOUT && call.name == request.name &&
                        call.parameterTypes.map { type -> type.toString() } == listOf(state)
                }
            }.instructions.toList()
            val hideable = steps.indexOfFirst(::isHideable)
            fun field(instruction: Instruction, opcode: Opcode) =
                ((instruction as? ReferenceInstruction)?.reference as? FieldReference)?.takeIf { instruction.opcode == opcode }
            val sheet = steps.take(hideable).mapNotNull { field(it, Opcode.IGET_OBJECT) }.last()
            val dismissed = steps.drop(hideable).firstNotNullOf { field(it, Opcode.SGET_OBJECT)?.takeIf { found -> found.type == state } }

            extensionMethod(EXTENSION_CLASS, "close", "V", listOf("Ljava/lang/Object;", "Ljava/lang/Object;", "Z")).method.addInstructions(
                0,
                """
                    check-cast p0, $WATCH_WHILE_LAYOUT
                    iget-object p1, p0, $sheet
                    invoke-virtual { p1, p2 }, ${(steps[hideable] as ReferenceInstruction).reference}
                    sget-object p1, $dismissed
                    invoke-virtual { p0, p1 }, $request
                    return-void
                """,
            )
            extensionMethod(EXTENSION_CLASS, "request", "V", listOf("Ljava/lang/Object;", "Ljava/lang/Object;")).method.addInstructions(
                0,
                """
                    check-cast p0, $WATCH_WHILE_LAYOUT
                    check-cast p1, $state
                    invoke-virtual { p0, p1 }, $request
                    return-void
                """,
            )
            extensionMethod(EXTENSION_CLASS, "possible", "Z").method.addInstructions(
                0,
                """
                    const/4 v0, 0x1
                    return v0
                """,
            )
        }
    }
}
