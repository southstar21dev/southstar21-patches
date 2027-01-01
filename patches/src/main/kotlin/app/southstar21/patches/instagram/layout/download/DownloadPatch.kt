package app.southstar21.patches.instagram.layout.download

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resource.resourceId
import app.southstar21.patches.instagram.layout.profilepicture.userClass
import app.southstar21.patches.instagram.misc.extension.sharedExtensionPatch
import app.southstar21.patches.instagram.shared.Constants.COMPATIBILITY_INSTAGRAM
import app.southstar21.patches.instagram.shared.isOwnCode
import app.southstar21.patches.instagram.shared.mediaClass
import app.southstar21.patches.x.shared.fillStub
import app.southstar21.util.markExtensionIncluded
import app.southstar21.util.optionalHook
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Field
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val PATCH = "Download button"
private const val OBJECT = "Ljava/lang/Object;"
private const val LIST = "Ljava/util/List;"
private const val VIDEO_VERSION = "Lcom/instagram/api/schemas/VideoVersionIntf;"
private const val VIDEO_VERSION_TREE = "Lcom/instagram/api/schemas/ImmutablePandoVideoVersion;"
private const val IMAGE_INFO = "Lcom/instagram/model/mediasize/ImageInfo;"
private const val IMAGE_INFO_TREE = "Lcom/instagram/model/mediasize/ImmutablePandoImageInfo;"
private const val IMAGE_URL = "Lcom/instagram/common/typedurl/ImageUrl;"

@Suppress("unused")
val downloadPatch = bytecodePatch(
    name = PATCH,
    description = "Adds a download button to posts in the feed and reels. It opens a small sheet where you pick " +
        "what to keep: photos, videos, only the sound or the cover, in the best quality Instagram has for them.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_INSTAGRAM)

    dependsOn(sharedExtensionPatch)

    execute {
        val media = mediaClass()
        fillMediaReaders(media)

        // Without the parts Instagram's own buttons are made of there is no button.
        val parts = optionalHook(PATCH, "button parts") { findButtonParts().also { fillButton(it) } }
        val feed = parts?.let { optionalHook(PATCH, "feed") { hookFeed(media, it) } }
        val reels = parts?.let { optionalHook(PATCH, "reels") { hookReels(media, it) } }
        if (feed == null && reels == null) {
            throw PatchException("Found no place for the button in this version of Instagram")
        }

        markExtensionIncluded(EXTENSION_CLASS)
    }
}

// region Reading a post

/** The key Instagram's models keep a field under: the hash code of the field's name. */
private fun key(field: String) = field.hashCode()

private fun Instruction.literal(): Int? = (this as? NarrowLiteralInstruction)?.narrowLiteral
private fun Instruction.string(): String? = ((this as? ReferenceInstruction)?.reference as? StringReference)?.string
private fun Instruction.method(): MethodReference? = (this as? ReferenceInstruction)?.reference as? MethodReference
private fun Instruction.field(): FieldReference? = (this as? ReferenceInstruction)?.reference as? FieldReference

private val MethodReference.types get() = parameterTypes.map { it.toString() }
private val Method.types get() = parameterTypes.map { it.toString() }
private val Method.code get() = implementation?.instructions?.toList() ?: emptyList()
private fun has(flags: Int, flag: AccessFlags) = flag.isSet(flags)

internal fun <T> List<T>.one(what: String): T = singleOrNull() ?: throw PatchException("Expected one $what, found $size")

context(context: BytecodePatchContext)
internal fun classOf(type: String): ClassDef = context.classDefByOrNull(type) ?: throw PatchException("No class $type")

/** The model class's getter for any of its fields by [key]. */
context(_: BytecodePatchContext)
internal fun fieldGetter(type: String): Method = classOf(type).methods.filter {
    has(it.accessFlags, AccessFlags.PUBLIC) && !has(it.accessFlags, AccessFlags.STATIC) &&
        it.returnType == OBJECT && it.types == listOf("I")
}.toList().one("field getter in $type")

/** The method of [tree] without parameters that reads the field [name], whose name its interface shares. */
context(_: BytecodePatchContext)
private fun getterOf(tree: String, name: String, returnType: String): Method = classOf(tree).methods.filter { m ->
    m.parameterTypes.isEmpty() && m.returnType == returnType && m.code.any { it.literal() == key(name) }
}.toList().one("getter of $name in $tree")

context(_: BytecodePatchContext)
private fun fillMediaReaders(media: String) {
    fun field(stub: String, type: String) {
        fillStub(
            EXTENSION_CLASS,
            stub,
            1,
            """
                check-cast p0, $type
                invoke-virtual { p0, p1 }, ${fieldGetter(type)}
                move-result-object v0
                return-object v0
            """,
        )
    }
    field("mediaField", media)
    field("userField", userClass())

    fun read(stub: String, type: String, name: String, returnType: String) = fillStub(
        EXTENSION_CLASS,
        stub,
        1,
        """
            check-cast p0, $type
            invoke-interface { p0 }, $type->$name()$returnType
            ${if (returnType == "I") "move-result v0\nreturn v0" else "move-result-object v0\nreturn-object v0"}
        """,
    )
    val int = "Ljava/lang/Integer;"
    read("videoUrl", VIDEO_VERSION, "getUrl", "Ljava/lang/String;")
    read("videoWidth", VIDEO_VERSION, getterOf(VIDEO_VERSION_TREE, "width", int).name, int)
    read("videoHeight", VIDEO_VERSION, getterOf(VIDEO_VERSION_TREE, "height", int).name, int)
    read("imageCandidates", IMAGE_INFO, getterOf(IMAGE_INFO_TREE, "candidates", LIST).name, LIST)
    read("imageUrl", IMAGE_URL, "getUrl", "Ljava/lang/String;")
    read("imageWidth", IMAGE_URL, "getWidth", "I")
    read("imageHeight", IMAGE_URL, "getHeight", "I")
}

// endregion

// region The button in the feed and Reels

/**
 * What Instagram's own buttons under a post are made of. The feed and Reels are drawn by Litho, which
 * builds its views from components, so the button has to be one too: a view added by hand is refused.
 */
private class ButtonParts(
    /** The icon component's class, and the one of its style. */
    val icon: String,
    val style: String,
    /** The class holding one property of a style, by what it's made from: a property and an object, or a size. */
    val objectItem: String,
    val sizeItem: String,
    /** The properties, as static fields. */
    val onClick: FieldReference,
    val viewTag: FieldReference,
    val description: FieldReference,
    val role: FieldReference,
    val width: FieldReference,
    val height: FieldReference,
    val emptyStyle: Field,
    /** The icon's field with its color. */
    val iconColor: FieldReference,
)

/** The enum constant [name], as the field the enum's class keeps it in. */
context(_: BytecodePatchContext)
private fun constant(enum: String, name: String): FieldReference {
    val code = classOf(enum).methods.first { it.name == "<clinit>" }.code
    val at = code.indexOfFirst { it.string() == name }
    if (at < 0) throw PatchException("No $name in $enum")
    return code.drop(at).firstNotNullOf { it.takeIf { i -> i.opcode == Opcode.SPUT_OBJECT }?.field() }
}

context(context: BytecodePatchContext)
private fun findButtonParts(): ButtonParts {
    val iconInit = FeedButtonsFingerprint.originalMethod.code
        .mapNotNull { it.method() }.first { it.name == "<init>" && isIconConstructor(it.types) }
    val icon = iconInit.definingClass
    val style = iconInit.types[1]
    val item = classOf(style).methods.first { it.name == "<init>" }.types
        .also { if (it.size != 2 || it[0] != style) throw PatchException("$style isn't built as expected") }[1]

    // The enums of the properties, by the names of their constants, which Instagram keeps.
    fun names(cls: ClassDef) = cls.methods.firstOrNull { it.name == "<clinit>" }?.code.orEmpty()
        .mapNotNullTo(HashSet()) { it.string() }
    val views = mutableListOf<String>()
    val words = mutableListOf<String>()
    val sizes = mutableListOf<String>()
    val items = mutableListOf<ClassDef>()
    context.classDefForEach { cls ->
        if (isOwnCode(cls.type)) return@classDefForEach
        if (item in cls.interfaces) items += cls
        if (cls.superclass != "Ljava/lang/Enum;") return@classDefForEach
        val names = names(cls)
        if ("ON_CLICK" in names && "VIEW_TAG" in names) views += cls.type
        if ("CONTENT_DESCRIPTION" in names && "ACCESSIBILITY_ROLE" in names) words += cls.type
        if ("WIDTH" in names && "HEIGHT" in names && "PADDING_START" in names) sizes += cls.type
    }
    val view = views.one("enum of view properties")
    val word = words.one("enum of accessibility properties")
    fun itemFrom(vararg parameters: String) = items.filter { cls ->
        cls.methods.any { it.name == "<init>" && it.types == parameters.toList() }
    }.map { it.type }.one("style item from ${parameters.toList()}")
    val objectItem = itemFrom(view, OBJECT)
    if (itemFrom(word, OBJECT) != objectItem) throw PatchException("The style items aren't shared")
    val size = sizes.filter { enum ->
        items.any { cls -> cls.methods.any { it.name == "<init>" && it.types == listOf(enum, "J") } }
    }.one("enum of sizes")

    // The constructor's fifth parameter is the color. The last word of its registers is the sixth.
    val init = classOf(icon).methods.first { it.name == "<init>" && isIconConstructor(it.types) }
    val color = init.implementation!!.registerCount - 2
    return ButtonParts(
        icon = icon,
        style = style,
        objectItem = objectItem,
        sizeItem = itemFrom(size, "J"),
        onClick = constant(view, "ON_CLICK"),
        viewTag = constant(view, "VIEW_TAG"),
        description = constant(word, "CONTENT_DESCRIPTION"),
        role = constant(word, "ACCESSIBILITY_ROLE"),
        width = constant(size, "WIDTH"),
        height = constant(size, "HEIGHT"),
        emptyStyle = classOf(style).fields.filter { has(it.accessFlags, AccessFlags.STATIC) }.toList()
            .one("empty style"),
        iconColor = init.code.first {
            it.opcode == Opcode.IPUT && (it as TwoRegisterInstruction).registerA == color
        }.field()!!,
    )
}

context(_: BytecodePatchContext)
private fun fillButton(parts: ButtonParts) {
    /** Adds the property [field] with the value in the registers [value] to the style in v0. */
    fun with(field: FieldReference, item: String, value: String, type: String) = """
        sget-object v1, $field
        new-instance v2, $item
        invoke-direct { v2, v1, $value }, $item-><init>(${field.type}$type)V
        new-instance v1, ${parts.style}
        invoke-direct { v1, v0, v2 }, ${parts.style}-><init>(${parts.style}${styleItem(parts)})V
        move-object v0, v1
    """
    fun with(field: FieldReference, register: String) = with(field, parts.objectItem, register, OBJECT)

    // icon(click, description, role, tag, width, height, color, onReel). Instagram keeps one drawable per picture and
    // colors that, so Reels, where it's white, needs another picture than the feed, where it follows the theme.
    fillStub(
        EXTENSION_CLASS,
        "icon",
        7,
        """
            const/4 v0, 0x0
            ${with(parts.onClick, "p0")}
            ${with(parts.description, "p1")}
            ${with(parts.role, "p2")}
            ${with(parts.viewTag, "p3")}
            ${with(parts.height, parts.sizeItem, "p6, p7", "J")}
            ${with(parts.width, parts.sizeItem, "p4, p5", "J")}
            move-object v2, v0
            sget-object v1, Landroid/widget/ImageView${'$'}ScaleType;->CENTER:Landroid/widget/ImageView${'$'}ScaleType;
            const/4 v3, 0x0
            const v4, ${resourceId(ResourceType.DRAWABLE, "instagram_download_outline_24")}
            if-eqz p9, :picture
            const v4, ${resourceId(ResourceType.DRAWABLE, "instagram_download_pano_outline_24")}
            :picture
            move/from16 v5, p8
            const/4 v6, 0x0
            new-instance v0, ${parts.icon}
            invoke-direct/range { v0 .. v6 }, ${parts.icon}-><init>(Landroid/widget/ImageView${'$'}ScaleType;${parts.style}Ljava/lang/Integer;IIZ)V
            return-object v0
        """,
    )
    fillStub(
        EXTENSION_CLASS,
        "iconColor",
        1,
        """
            instance-of v0, p0, ${parts.icon}
            if-eqz v0, :other
            check-cast p0, ${parts.icon}
            iget v0, p0, ${parts.iconColor}
            :other
            return v0
        """,
    )
}

context(_: BytecodePatchContext)
private fun styleItem(parts: ButtonParts): String = classOf(parts.style).methods.first { it.name == "<init>" }.types[1]

private fun Instruction.isListAdd() = opcode == Opcode.INVOKE_VIRTUAL && method()?.let {
    it.name == "add" && it.types == listOf(OBJECT) && it.returnType == "Z"
} == true

/** The only field of [type] holding a post. */
context(_: BytecodePatchContext)
internal fun mediaFieldOf(type: String, media: String): Field = classOf(type).fields.filter {
    it.type == media && !has(it.accessFlags, AccessFlags.STATIC)
}.toList().one("post in $type")

/** The feed: hands the list Save was just added to, and the row's data, to the extension. */
context(context: BytecodePatchContext)
private fun hookFeed(media: String, parts: ButtonParts) {
    val method = FeedButtonsFingerprint.method
    val code = method.instructions.toList()
    val saveId = FeedButtonsFingerprint.instructionMatches.first().index
    val icon = (saveId until code.size).firstOrNull { i ->
        code[i].method()?.let { it.name == "<init>" && it.definingClass == parts.icon } == true
    } ?: throw PatchException("Save isn't an icon")
    val save = when (val call = code[icon]) {
        is RegisterRangeInstruction -> call.startRegister
        else -> (call as FiveRegisterInstruction).registerC
    }
    // It's made in one register and may be handed to its constructor in another.
    val made = (icon downTo 0).first {
        code[it].opcode == Opcode.NEW_INSTANCE && (code[it] as ReferenceInstruction).reference.toString() == parts.icon
    }.let { (code[it] as OneRegisterInstruction).registerA }
    // Other patches may have put a call of theirs in between.
    val add = (icon until minOf(icon + 16, code.size)).firstOrNull {
        code[it].isListAdd() && (code[it] as FiveRegisterInstruction).registerD in setOf(made, save)
    }
        ?: throw PatchException("Save isn't added to a list")
    val list = (code[add] as FiveRegisterInstruction).registerC

    // The row's data: Save reads from it whether it should be there, just before.
    val (state, register) = (add downTo 0).firstNotNullOfOrNull { i ->
        val type = code[i].takeIf { it is TwoRegisterInstruction }?.field()?.definingClass ?: return@firstNotNullOfOrNull null
        if (context.classDefByOrNull(type)?.fields?.any { it.type == media } != true) return@firstNotNullOfOrNull null
        type to (code[i] as TwoRegisterInstruction).registerB
    } ?: throw PatchException("No post next to Save")
    if (list > 15 || register > 15) throw PatchException("The feed's registers are out of reach")

    fillReader("feedMedia", state, listOf(mediaFieldOf(state, media)))
    method.addInstruction(add + 1, "invoke-static { v$list, v$register }, $EXTENSION_CLASS->onFeedButtons($LIST$OBJECT)V")
}

/** Reels: puts the button on top of the column of buttons, in a column of its own around both. */
context(context: BytecodePatchContext)
private fun hookReels(media: String, parts: ButtonParts) {
    val method = ReelButtonsFingerprint.method
    val code = method.instructions.toList()
    val columnId = ReelButtonsFingerprint.instructionMatches.first().index
    val add = (columnId until code.size).firstOrNull { code[it].isListAdd() }
        ?: throw PatchException("The buttons aren't added to a list")
    val (list, buttons) = (code[add] as FiveRegisterInstruction).run { registerC to registerD }
    val row = code[add + 1]
    val rowType = ((row as? ReferenceInstruction)?.reference)?.toString()
    // The buttons' register is free again right after: the row they go in is made in it.
    if (row.opcode != Opcode.NEW_INSTANCE || (row as OneRegisterInstruction).registerA != buttons) {
        throw PatchException("The buttons aren't put in a row")
    }

    // This component's own register must still hold it.
    val self = method.implementation!!.registerCount - 2
    if (code.any { it.opcode.setsRegister() && (it as? OneRegisterInstruction)?.registerA == self }) {
        throw PatchException("The component's register is used again")
    }

    // The post: read in this method from the reel, which is read from the page's data.
    val reel = code.firstNotNullOfOrNull { i ->
        i.field()?.takeIf { i.opcode == Opcode.IGET_OBJECT && it.type == media && it.definingClass != method.definingClass }
    } ?: throw PatchException("No post in a reel")
    val page = code.mapNotNull { i -> i.field()?.takeIf { i.opcode == Opcode.IGET_OBJECT && it.type == reel.definingClass } }
        .firstOrNull { p -> classOf(method.definingClass).fields.count { it.type == p.definingClass } == 1 }
        ?: throw PatchException("No reel in a page")
    val own = classOf(method.definingClass).fields.first { it.type == page.definingClass }
    fillReader("reelMedia", method.definingClass, listOf(own, page, reel))

    // The column: made like the row, without its reversed order and wrap.
    val container = classOf(rowType!!).superclass!!
    val columns = mutableListOf<Pair<String, List<String>>>()
    context.classDefForEach { cls ->
        if (cls.superclass != container || cls.type == rowType) return@classDefForEach
        cls.methods.filter { it.name == "<init>" && it.types.takeLast(2) == listOf(LIST, "Z") }
            .forEach { columns += cls.type to it.types }
    }
    val (column, parameters) = columns.one("column")
    // No style is an empty one, which it insists on. Everything else may be missing.
    if (parts.style !in parameters) throw PatchException("The column has no style")
    val nothing = parameters.dropLast(2).mapIndexed { i, type ->
        if (type == parts.style) "sget-object v${i + 1}, ${parts.emptyStyle}" else "const/4 v${i + 1}, 0x0"
    }.joinToString("\n")
    fillStub(
        EXTENSION_CLASS,
        "column",
        parameters.size + 1,
        """
            $nothing
            move-object/from16 v${parameters.size - 1}, p0
            const/4 v${parameters.size}, 0x0
            new-instance v0, $column
            invoke-direct/range { v0 .. v${parameters.size} }, $column-><init>(${parameters.joinToString("")})V
            return-object v0
        """,
    )

    method.addInstructions(
        add + 1,
        """
            move-object/from16 v$buttons, p0
            invoke-static { v$list, v$buttons }, $EXTENSION_CLASS->onReelButtons($LIST$OBJECT)V
        """,
    )
}

/** Fills the stub [name] to follow [path] from an object of [type], stopping at null. */
context(_: BytecodePatchContext)
private fun fillReader(name: String, type: String, path: List<FieldReference>) {
    val steps = path.joinToString("\n") {
        """
            if-eqz p0, :none
            iget-object p0, p0, $it
        """
    }
    fillStub(
        EXTENSION_CLASS,
        name,
        1,
        """
            check-cast p0, $type
            $steps
            return-object p0
            :none
            const/4 v0, 0x0
            return-object v0
        """,
    )
}

// endregion
