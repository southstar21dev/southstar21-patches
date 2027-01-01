package app.southstar21.patches.chrome.shared

import app.morphe.patcher.StringComparisonType
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/*
 * Finding Chrome's obfuscated code. Everything here finds exactly one thing or stops the patch run and
 * says what it was looking for: a hook in the wrong place would only show once the browser runs.
 */

/** The only one there is, or a failed patch run that names [what] was looked for. */
internal fun <T> Collection<T>.theOnly(what: String): T = singleOrNull() ?: throw PatchException(
    "Chrome changed: expected one $what, found $size. This version of Chrome isn't supported.",
)

/** What must be there, or a failed patch run that names [what] is missing. */
internal fun <T : Any> T?.orChanged(what: String): T = this ?: throw PatchException("Chrome changed: $what isn't there. This version of Chrome isn't supported.")

/** The only class of the app holding the string [text], and matching [filter]. Those that patches bring along don't count. */
context(patchContext: BytecodePatchContext)
internal fun classWithString(text: String, filter: (ClassDef) -> Boolean = { true }): ClassDef = patchContext.classDefByStrings(text, StringComparisonType.EQUALS).distinctBy { it.type }
    .filter { !it.type.startsWith("Lapp/") && filter(it) }
    .theOnly("class with \"$text\"")

context(patchContext: BytecodePatchContext)
internal fun classOf(type: String): ClassDef = patchContext.classDefByOrNull(type).orChanged("class $type")

/** The only method of this class matching [filter]. */
internal fun ClassDef.method(what: String, filter: (Method) -> Boolean): Method = methods.filter(filter).theOnly("$what in $type")

internal val Method.isStatic get() = AccessFlags.STATIC.isSet(accessFlags)

internal val Method.parameters1 get() = parameterTypes.map { it.toString() }

internal fun Method.takes(vararg types: String) = parameters1 == types.toList()

internal val Method.code: List<Instruction> get() = if (implementation == null) emptyList() else instructions.toList()

internal val Instruction.string get() = ((this as? ReferenceInstruction)?.reference as? StringReference)?.string

internal val Instruction.call get() = (this as? ReferenceInstruction)?.reference as? MethodReference

/** Whether the called method takes [parameters] and gives a [returnType]. */
internal fun MethodReference.has(returnType: String, vararg parameters: String) = this.returnType == returnType && parameterTypes.map { it.toString() } == parameters.toList()

/** The method as the patcher can change it. */
context(patchContext: BytecodePatchContext)
internal fun mutable(method: Method): MutableMethod = patchContext.mutableClassDefBy(method.definingClass).methods
    .filter { it.name == method.name && it.parameters1 == method.parameters1 && it.returnType == method.returnType }
    .theOnly("method $method")
