package app.southstar21.patches.instagram.misc.packagename

import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val INTENT = "Landroid/content/Intent;"
private const val COMPONENT = "Landroid/content/ComponentName;"
private const val PACKAGES = "Landroid/content/pm/PackageManager;"
private const val RESOURCES = "Landroid/content/res/Resources;"
private const val PARCEL = "Landroid/os/Parcel;"
private const val STRING = "Ljava/lang/String;"

/** How far after the name is loaded its use is looked for, in instructions. */
private const val REACH = 80

private val Instruction.string get() = ((this as? ReferenceInstruction)?.reference as? StringReference)?.string
private val Instruction.call get() = (this as? ReferenceInstruction)?.reference as? MethodReference

internal fun stringsOf(method: Method): List<String> = method.implementation?.instructions?.mapNotNull { it.string }.orEmpty()

/** The registers an invoke hands over, in order. */
private val Instruction.arguments: List<Int>
    get() = when (this) {
        is FiveRegisterInstruction -> listOf(registerC, registerD, registerE, registerF, registerG).take(registerCount)
        is RegisterRangeInstruction -> (startRegister until startRegister + registerCount).toList()
        else -> emptyList()
    }

/**
 * The strings to change in [method], by instruction: the names of the app's own providers and permissions, and
 * its own package name where Android is asked about it or where it's compared with the name Android gave. In
 * [ours], the extension of these patches, the name always stands for the app itself.
 */
internal fun movedStrings(method: Method, names: ManifestNames, to: String, ours: Boolean): Map<Int, String> {
    val code = method.implementation?.instructions?.toList() ?: return emptyMap()
    val moved = mutableMapOf<Int, String>()
    code.forEachIndexed { index, instruction ->
        val string = instruction.string ?: return@forEachIndexed
        val value = if (string == INSTAGRAM) to.takeIf { ours || isAskedOfAndroid(code, index) } else names.moved(string, to)
        if (value != null) moved[index] = value
    }
    return moved
}

/** Whether the package name loaded at [index] goes to Android, or is held against the name Android gave. */
private fun isAskedOfAndroid(code: List<Instruction>, index: Int): Boolean {
    val register = (code[index] as OneRegisterInstruction).registerA
    for (at in index + 1 until minOf(code.size, index + REACH)) {
        val instruction = code[at]
        val call = instruction.call
        if (call == null) {
            // Loaded with something else before anything used it.
            if (instruction.opcode.setsRegister() && (instruction as? OneRegisterInstruction)?.registerA == register) return false
            continue
        }
        val arguments = instruction.arguments
        if (register !in arguments) continue
        return when (call.definingClass) {
            INTENT -> call.name == "setPackage" || call.name == "setClassName"

            COMPONENT, PACKAGES -> true

            // The app's resources move to the new package with it.
            RESOURCES -> call.name == "getIdentifier"

            // Google Play checks that the caller's name is the caller's own.
            PARCEL -> call.name == "writeString"

            STRING -> (call.name == "equals" || call.name == "contains") &&
                comesFromAndroid(code, at, arguments.first { it != register })

            else -> false
        }
    }
    return false
}

/** Whether [register] holds, at [index], a package name read from Android. */
private fun comesFromAndroid(code: List<Instruction>, index: Int, register: Int): Boolean {
    for (at in index - 1 downTo 1) {
        val instruction = code[at]
        if (!instruction.opcode.setsRegister() || (instruction as? OneRegisterInstruction)?.registerA != register) continue
        val call = code[at - 1].call ?: return false
        return call.name == "getPackageName" || call.name == "getNameForUid"
    }
    return false
}
