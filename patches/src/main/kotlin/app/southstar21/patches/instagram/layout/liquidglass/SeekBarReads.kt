package app.southstar21.patches.instagram.layout.liquidglass

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.southstar21.patches.instagram.shared.isOwnCode
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

internal const val SEEK_BAR_CLASS =
    "Lapp/southstar21/extension/instagram/liquidglass/ReelSeekBarConfig;"

/**
 * The server setting (ig_android_iv_video_scrubber) behind the seek bar under a reel, on 457: the
 * shortest ordinary reel that gets one, in seconds, read three times (whether a reel gets the bar,
 * whether its bar is the kind hidden until a hold, and the Reels progress controller's limits),
 * and whether a short reel's bar is that hidden kind, read once. Two of the reads share one read
 * call with the ads' own values, picked in a branch before it.
 */
internal const val SEEK_MIN_SECONDS_KEY = 0x8208b100291340L
internal const val SEEK_HIDDEN_KEY = 0x8108b1001031dcL
internal const val SEEK_KEY_READS = 4

private val SEEK_KEYS = setOf(SEEK_MIN_SECONDS_KEY, SEEK_HIDDEN_KEY)

/**
 * Hands every read of the seek bar settings to the extension: just before it, the key read (kept
 * per thread), and right after, the value read, for the one to use instead. A read whose key is
 * neither (the ads' values, any other setting read with the same call) keeps its value.
 *
 * Nothing is changed unless exactly [expected] reads are found.
 */
internal fun BytecodePatchContext.hookSeekBarReads(expected: Int) {
    val hits = mutableListOf<Pair<ClassDef, Method>>()
    classDefForEach { classDef ->
        if (isOwnCode(classDef.type)) return@classDefForEach
        classDef.methods.forEach { method ->
            val loads = method.implementation?.instructions?.any { ins ->
                ins.opcode == Opcode.CONST_WIDE && (ins as WideLiteralInstruction).wideLiteral in SEEK_KEYS
            } == true
            if (loads) hits += classDef to method
        }
    }
    val found = hits.sumOf { (_, method) -> method.seekReads().size }
    check(found == expected) { "$found of $expected seek bar setting reads found" }
    for ((classDef, method) in hits) {
        val mutable = mutableClassDefBy(classDef).methods.first {
            it.name == method.name && it.returnType == method.returnType &&
                it.parameterTypes.map { p -> p.toString() } == method.parameterTypes.map { p -> p.toString() }
        }
        mutable.hookSeekReads()
    }
}

private fun Instruction.loadsWide(register: Int) = opcode in WIDE_CONSTS && (this as OneRegisterInstruction).registerA == register

private fun Instruction.isSeekKey() = opcode == Opcode.CONST_WIDE && (this as WideLiteralInstruction).wideLiteral in SEEK_KEYS

private val WIDE_CONSTS = setOf(Opcode.CONST_WIDE, Opcode.CONST_WIDE_16, Opcode.CONST_WIDE_32, Opcode.CONST_WIDE_HIGH16)
private val ENDS = setOf(Opcode.GOTO, Opcode.GOTO_16, Opcode.GOTO_32, Opcode.RETURN, Opcode.RETURN_WIDE, Opcode.RETURN_OBJECT, Opcode.RETURN_VOID, Opcode.THROW)

/**
 * Whether a seek bar key loaded into [register] reaches the read at [read]: loaded on the way
 * there with nothing loaded over it, or loaded just before a goto that lands on the way there
 * (Instagram picks the ads' key or the reel's in a branch, then reads either in one place).
 */
private fun reachedBySeekKey(instructions: List<Instruction>, read: Int, register: Int): Boolean {
    for (i in read - 1 downTo 0) {
        val ins = instructions[i]
        if (ins.loadsWide(register)) {
            if (ins.isSeekKey()) return true
            break
        }
        if (ins.opcode in ENDS) break
    }
    val addresses = IntArray(instructions.size + 1)
    instructions.forEachIndexed { i, ins -> addresses[i + 1] = addresses[i] + ins.codeUnits }
    for (c in 0 until instructions.size - 1) {
        val load = instructions[c]
        val jump = instructions[c + 1]
        if (!load.isSeekKey() || (load as OneRegisterInstruction).registerA != register) continue
        if (jump.opcode !in setOf(Opcode.GOTO, Opcode.GOTO_16, Opcode.GOTO_32)) continue
        val target = addresses.indexOf(addresses[c + 1] + (jump as OffsetInstruction).codeOffset)
        if (target < 0 || target > read) continue
        if ((target until read).none { instructions[it].loadsWide(register) }) return true
    }
    return false
}

/** A read: where its call is, the key's first register, its result's register and whether that is a long. */
private data class SeekRead(val index: Int, val key: Int, val result: Int, val wide: Boolean)

private fun Method.seekReads(): List<SeekRead> {
    val instructions = implementation!!.instructions.toList()
    // Reads that take one of those registers as their only long and give back a long or a
    // boolean, right taken by a move-result.
    val reads = instructions.withIndex().mapNotNull { (index, ins) ->
        if (ins.opcode != Opcode.INVOKE_INTERFACE && ins.opcode != Opcode.INVOKE_STATIC) return@mapNotNull null
        val ref = (ins as ReferenceInstruction).reference as MethodReference
        if (ref.returnType != "J" && ref.returnType != "Z") return@mapNotNull null
        val params = ref.parameterTypes.map { it.toString() }
        if (params.count { it == "J" } != 1) return@mapNotNull null
        val call = ins as FiveRegisterInstruction
        val registers = listOf(call.registerC, call.registerD, call.registerE, call.registerF, call.registerG)
        // The long's place among the registers: after the instance (for an interface call) and
        // whatever comes before it, a long taking two.
        var at = if (ins.opcode == Opcode.INVOKE_INTERFACE) 1 else 0
        for (p in params) {
            if (p == "J") break
            at += if (p == "D") 2 else 1
        }
        val key = registers[at]
        if (!reachedBySeekKey(instructions, index, key)) return@mapNotNull null
        val next = instructions.getOrNull(index + 1) ?: return@mapNotNull null
        val wide = ref.returnType == "J"
        if (next.opcode != (if (wide) Opcode.MOVE_RESULT_WIDE else Opcode.MOVE_RESULT)) return@mapNotNull null
        SeekRead(index, key, (next as OneRegisterInstruction).registerA, wide)
    }
    return reads
}

private fun MutableMethod.hookSeekReads() {
    seekReads().asReversed().forEach { (index, key, register, wide) ->
        addInstructions(
            index + 2,
            if (wide) {
                """
                    invoke-static/range { v$register .. v${register + 1} }, $SEEK_BAR_CLASS->answer(J)J
                    move-result-wide v$register
                """
            } else {
                """
                    invoke-static/range { v$register .. v$register }, $SEEK_BAR_CLASS->answer(Z)Z
                    move-result v$register
                """
            },
        )
        addInstructions(index, "invoke-static/range { v$key .. v${key + 1} }, $SEEK_BAR_CLASS->ask(J)V")
    }
}
