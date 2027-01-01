package app.southstar21.patches.chrome.misc.signin

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import app.morphe.patcher.util.smali.ExternalLabel
import app.southstar21.patches.chrome.shared.Constants.COMPATIBILITY_CHROME
import app.southstar21.patches.chrome.shared.call
import app.southstar21.patches.chrome.shared.classWithString
import app.southstar21.patches.chrome.shared.code
import app.southstar21.patches.chrome.shared.fillStub
import app.southstar21.patches.chrome.shared.has
import app.southstar21.patches.chrome.shared.isStatic
import app.southstar21.patches.chrome.shared.method
import app.southstar21.patches.chrome.shared.mutable
import app.southstar21.patches.chrome.shared.orChanged
import app.southstar21.patches.chrome.shared.string
import app.southstar21.patches.chrome.shared.takes
import app.southstar21.patches.chrome.shared.theOnly
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import org.w3c.dom.Element

private const val PATCH_NAME = "Sign in with MicroG"
private const val SIGN_IN = "Lapp/southstar21/extension/chrome/signin/MicroGSignIn;"

private const val MICROG = "app.morphe.android.gms"
private const val PLAY_SERVICES = "com.google.android.gms"

/** SHA-1 of Google's certificate for Chrome, of which the SHA-256 is in COMPATIBILITY_CHROME. Read from the 159.0.8154.112 files. */
private const val CHROME_SHA1 = "38918a453d07199354f8b19af05ec6562ced5788"

private const val CONTEXT = "Landroid/content/Context;"
private const val BUNDLE = "Landroid/os/Bundle;"
private const val ACCOUNT = "Landroid/accounts/Account;"
private const val ACCOUNT_MANAGER = "Landroid/accounts/AccountManager;"
private const val PROVIDER_CLIENT = "Landroid/content/ContentProviderClient;"
private const val STRING = "Ljava/lang/String;"

/** What MicroG reads about an app that isn't signed by Google: whom it signs in for. And that Chrome may see MicroG. */
private val microGManifestPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val manifest = document.documentElement
            fun child(parent: Element, name: String) = document.createElement(name).also { parent.appendChild(it) }
            val application = manifest.getElementsByTagName("application").item(0) as Element
            mapOf(
                "$MICROG.SPOOFED_PACKAGE_NAME" to "com.android.chrome",
                "$MICROG.SPOOFED_PACKAGE_SIGNATURE" to CHROME_SHA1,
            ).forEach { (name, value) ->
                child(application, "meta-data").apply {
                    setAttribute("android:name", name)
                    setAttribute("android:value", value)
                }
            }
            val queries = manifest.getElementsByTagName("queries").item(0) as Element? ?: child(manifest, "queries")
            child(queries, "package").setAttribute("android:name", MICROG)
        }
    }
}

@Suppress("unused")
val chromeMicroGSignInPatch = bytecodePatch(
    name = PATCH_NAME,
    description = "Signs Chrome in to Google through Morphe's MicroG, the one patched YouTube and YouTube Music use, as " +
        "Google turns a patched Chrome away. Install MicroG first. Only the accounts and their sign-in go through it, " +
        "and only if it's signed by Morphe. Safe Browsing and everything else stay with Google Play services. " +
        "MicroG tells Google that this is the original Chrome. Google's Password Manager and passkeys don't work with it.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_CHROME)
    extendWith("extensions/chrome.mpe")
    dependsOn(microGManifestPatch)

    execute {
        // Everything is looked up before anything is changed.
        val accounts = findAccounts()
        val adding = classWithString("Signin_AddAccountToDevice") { it.methods.any { method -> method.addsAccount() } }
            .method("adding of an account") { it.addsAccount() }
        val newClient = findNewClientSwitch()

        hookAccounts(accounts)
        mutable(adding).apply {
            val at = instructions.indices.filter { instructions[it].addsAccount() }.theOnly("adding of an account in $name")
            replaceCall(
                at,
                "$SIGN_IN->addAccount($ACCOUNT_MANAGER$STRING$STRING[$STRING${BUNDLE}Landroid/app/Activity;" +
                    "Landroid/accounts/AccountManagerCallback;Landroid/os/Handler;)Landroid/accounts/AccountManagerFuture;",
            )
        }
        newClient.forEach { (method, answers) ->
            mutable(method).apply {
                answers.forEach { replaceInstruction(it, "const/16 v${(instructions[it] as OneRegisterInstruction).registerA}, 0x0") }
            }
        }

        // Without it, Android's list of accounts opens under the message.
        optionalHook(PATCH_NAME, "Android's list of accounts") {
            fun Method.opensList() = isStatic && returnType == "V" && takes("Landroid/app/Activity;") &&
                code.any { it.string == "android.settings.SYNC_SETTINGS" }
            val open = classWithString("android.settings.SYNC_SETTINGS") { it.methods.any { method -> method.opensList() } }
                .method("opening of Android's accounts") { it.opensList() }
            mutable(open).apply {
                addInstructionsWithLabels(
                    0,
                    """
                        invoke-static { }, $SIGN_IN->saidWhy()Z
                        move-result v0
                        if-eqz v0, :open
                        return-void
                    """,
                    ExternalLabel("open", instructions.first()),
                )
            }
        }
    }
}

/** Chrome's copy of Google's GoogleAuthUtil: the one class that lists accounts and gets and drops their tokens. */
private class Accounts(
    val owner: ClassDef,
    /** Google's check of Play services, which others in Chrome use too: it stays as it is. */
    val check: MethodReference,
    /** The two methods that call it. */
    val checked: List<Method>,
    /** The check as the token calls use it, with the errors those give. */
    val tokenCheck: Method,
    val list: Method,
    val token: Method,
    val capabilities: Method,
    /** The account in the question about an account's capabilities. */
    val asked: FieldReference,
    /** How Chrome makes its error for missing Play services: its class, and what it starts it with. */
    val missing: Pair<String, MethodReference>,
)

context(_: BytecodePatchContext)
private fun findAccounts(): Accounts {
    val owner = classWithString("SecurityException while bind to auth service: ")
    val checks = classWithString("GooglePlayServices not available due to error ")
    val check = checks.method("check of Google Play services") {
        it.isStatic && it.returnType == "V" && it.takes(CONTEXT) &&
            it.code.any { line -> line.string == "GooglePlayServices not available due to error " }
    }
    val checked = owner.methods.filter { method -> method.code.any { it.calls(check) } }
    if (checked.size != 2) null.orChanged("the check before accounts and before tokens (found ${checked.size})")
    val list = owner.method("list of accounts") { it.isStatic && it.code.any { line -> line.string == "get_accounts" } }
    val token = owner.method("token of an account") {
        it.isStatic && it.takes(CONTEXT, ACCOUNT, STRING, BUNDLE) && it.returnType != STRING
    }
    val capabilities = owner.method("capabilities of an account") {
        it.isStatic && it.returnType == "I" && it.parameterTypes.size == 2 && it.parameterTypes[0].toString() == CONTEXT
    }
    val asked = capabilities.code.mapNotNull { it.field }.first { it.type == ACCOUNT }
    if (asked.definingClass != capabilities.parameterTypes[1].toString()) null.orChanged("the account whose capabilities are asked")
    val tokenCheck = checked.filter { it.returnType == "V" }.theOnly("check before tokens")
    val before = (checked - tokenCheck).single()
    val made = before.code.withIndex().filter { it.value.opcode == Opcode.NEW_INSTANCE && it.value.type.orEmpty().endsWith("NotAvailableException;") }
        .theOnly("error for missing Google Play services")
    val start = before.code[made.index + 1].call.takeIf { it?.name == "<init>" && it.has("V") }.orChanged("the start of that error")
    return Accounts(owner, check, checked, tokenCheck, list, token, capabilities, asked, made.value.type!! to start)
}

context(patchContext: BytecodePatchContext)
private fun hookAccounts(accounts: Accounts) {
    fillStub(
        SIGN_IN,
        "refuse",
        1,
        """
            new-instance v0, ${accounts.missing.first}
            invoke-direct { v0 }, ${accounts.missing.second}
            throw v0
        """,
    )
    // Only these two calls change. The check itself, and everyone else's use of it, stays.
    accounts.checked.forEach { method ->
        mutable(method).apply {
            instructions.indices.filter { instructions[it].calls(accounts.check) }
                .forEach { replaceCall(it, "$SIGN_IN->check($CONTEXT)V") }
        }
    }

    // Where tokens come from: a service bound by its name.
    val start = accounts.owner.method("start of the class") { it.name == "<clinit>" }
    mutable(start).apply {
        val at = instructions.indices.filter { instructions[it].string == PLAY_SERVICES }.theOnly("package of the token service")
        if (instructions[at + 1].string != "$PLAY_SERVICES.auth.GetToken") null.orChanged("the token service")
        replaceString(at, MICROG)
    }

    // Where the list comes from: a content provider.
    mutable(accounts.list).apply {
        val authority = instructions.indices.filter { instructions[it].string == "$PLAY_SERVICES.auth.accounts" }.theOnly("provider of the accounts")
        replaceString(authority, "$MICROG.auth.accounts")
        val asks = instructions.indices.filter { instructions[it].call?.definingClass == PROVIDER_CLIENT && instructions[it].call?.name == "call" }
            .theOnly("question for the accounts")
        replaceCall(asks, "$SIGN_IN->accounts($PROVIDER_CLIENT$STRING$STRING$BUNDLE)$BUNDLE")
    }

    // The account goes out with the type MicroG has for it.
    mutable(accounts.token).apply {
        val at = instructions.indices.filter { instructions[it].opcode == Opcode.IPUT_OBJECT && instructions[it].field?.type == ACCOUNT }
            .theOnly("account of the token")
        val account = (instructions[at] as TwoRegisterInstruction).registerA
        addInstructions(
            at,
            """
                invoke-static/range { v$account .. v$account }, $SIGN_IN->forMicroG($ACCOUNT)$ACCOUNT
                move-result-object v$account
            """,
        )
    }
    // Chrome makes the question for this one call, so its account can be changed in place. It asks without a check
    // of its own, and gets the one the tokens have.
    val question = accounts.asked.definingClass
    patchContext.mutableClassDefBy(question).fields.filter { it.name == accounts.asked.name && it.type == ACCOUNT }
        .theOnly("account in $question")
        .let { it.setAccessFlags(it.accessFlags and AccessFlags.FINAL.value.inv()) }
    mutable(accounts.capabilities).addInstructions(
        0,
        """
            invoke-static { p0 }, ${accounts.owner.type}->${accounts.tokenCheck.name}($CONTEXT)V
            iget-object v0, p1, $question->${accounts.asked.name}:$ACCOUNT
            invoke-static { v0 }, $SIGN_IN->forMicroG($ACCOUNT)$ACCOUNT
            move-result-object v0
            iput-object v0, p1, $question->${accounts.asked.name}:$ACCOUNT
        """,
    )
}

/**
 * Google can move Chrome's accounts to a newer way of asking Play services from its servers, one MicroG doesn't
 * have. That switch stays off for accounts: each method that asks for it, with where it gets the answer.
 */
context(patchContext: BytecodePatchContext)
private fun findNewClientSwitch(): Map<Method, List<Int>> {
    val name = "MigrateAccountManagerDelegate"
    val start = classWithString(name) { it.methods.any { method -> method.name == "<clinit>" && method.code.any { line -> line.string == name } } }
        .method("list of switches") { it.name == "<clinit>" }
    // The switch's name, the call that makes the switch with it, and the field it's put in.
    val after = start.code.dropWhile { it.string != name }
    val switch = after.first { it.opcode == Opcode.SPUT_OBJECT }.field.orChanged("the switch $name")
    val made = after[1].call.takeIf { it?.name == "<init>" && it.definingClass == switch.type }.orChanged("the making of the switch $name")
    if (made.parameterTypes.none { it.toString() == STRING }) null.orChanged("the switch $name")

    val found = mutableMapOf<Method, List<Int>>()
    patchContext.classDefForEach { classDef ->
        if (classDef.type.startsWith("Lapp/")) return@classDefForEach
        classDef.methods.forEach { method ->
            val lines = method.implementation?.instructions ?: return@forEach
            if (lines.none { it.opcode == Opcode.SGET_OBJECT && it.field.isSame(switch) }) return@forEach
            val code = lines.toList()
            found[method] = code.indices.filter { code[it].opcode == Opcode.SGET_OBJECT && code[it].field.isSame(switch) }.map { at ->
                if (code[at + 1].call?.let { it.definingClass == switch.type && it.has("Z") } != true || code[at + 2].opcode != Opcode.MOVE_RESULT) {
                    null.orChanged("the answer of the switch $name in $method")
                }
                at + 2
            }
        }
    }
    if (found.isEmpty()) null.orChanged("the use of the switch $name")
    return found
}

private val Instruction.field get() = (this as? ReferenceInstruction)?.reference as? FieldReference

private val Instruction.type get() = ((this as? ReferenceInstruction)?.reference as? TypeReference)?.type

private fun FieldReference?.isSame(other: FieldReference) = this != null && name == other.name && definingClass == other.definingClass

private fun Instruction.calls(method: MethodReference) = call?.let {
    it.definingClass == method.definingClass && it.name == method.name && it.returnType == method.returnType &&
        it.parameterTypes.map(CharSequence::toString) == method.parameterTypes.map(CharSequence::toString)
} == true

private fun Instruction.addsAccount() = call?.let { it.definingClass == ACCOUNT_MANAGER && it.name == "addAccount" } == true

private fun Method.addsAccount() = code.any { it.addsAccount() }

/** Puts a static [target] in place of the call at [index], with the same registers: the object it was called on comes first. */
private fun MutableMethod.replaceCall(index: Int, target: String) {
    val registers = when (val call = instructions[index]) {
        is RegisterRangeInstruction -> "/range { v${call.startRegister} .. v${call.startRegister + call.registerCount - 1} }"

        is FiveRegisterInstruction -> listOf(call.registerC, call.registerD, call.registerE, call.registerF, call.registerG)
            .take(call.registerCount).joinToString(prefix = " { ", postfix = " }") { "v$it" }

        else -> null.orChanged("the call at $index in $name")
    }
    replaceInstruction(index, "invoke-static$registers, $target")
}

private fun MutableMethod.replaceString(index: Int, text: String) = replaceInstruction(index, "const-string v${(instructions[index] as OneRegisterInstruction).registerA}, \"$text\"")
