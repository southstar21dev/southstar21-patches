package app.southstar21.patches.chrome.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_CHROME = Compatibility(
        name = "Chrome",
        packageName = "com.android.chrome",
        // Chrome only comes as split bundles. Below Android 12L they need Google's Trichrome library next to them.
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x1A73E8,
        // SHA-256 of Google's signing certificate for Chrome, read from the 159.0.8154.112 files.
        signatures = setOf("f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83"),
        targets = listOf(
            AppTarget(
                version = "159.0.8154.112",
                minSdk = 32,
            ),
        ),
    )
}
