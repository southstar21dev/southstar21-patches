package app.southstar21.patches.instagram.layout.download

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.resource.ResourceType
import app.morphe.patcher.resourceLiteral
import app.southstar21.patches.instagram.shared.isOwnCode

internal const val EXTENSION_CLASS = "Lapp/southstar21/extension/instagram/download/DownloadPatch;"

private const val SCALE_TYPE = "Landroid/widget/ImageView\$ScaleType;"

/** The constructor of an icon in Instagram's buttons: how it's scaled, its style, its selected color, picture, color. */
internal fun isIconConstructor(parameters: List<String>): Boolean = parameters.size == 6 && parameters[0] == SCALE_TYPE && parameters[1].startsWith("L") &&
    parameters.drop(2) == listOf("Ljava/lang/Integer;", "I", "I", "Z")

/** Draws the row of buttons under a feed post. Save is the last of them, in a list of its own at the end. */
internal object FeedButtonsFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("L"),
    filters = listOf(resourceLiteral(ResourceType.ID, "row_feed_button_save")),
    custom = { _, classDef -> !isOwnCode(classDef.type) },
)

/** Draws a reel's column of buttons, with the row around it. */
internal object ReelButtonsFingerprint : Fingerprint(
    returnType = "L",
    parameters = listOf("L"),
    strings = listOf("clips_ufi_component"),
    filters = listOf(resourceLiteral(ResourceType.ID, "clips_ufi_component")),
    custom = { method, classDef -> !isOwnCode(classDef.type) && method.name != "<init>" },
)
