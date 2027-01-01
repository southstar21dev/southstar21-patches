package app.southstar21.patches.reddit.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_REDDIT = Compatibility(
        name = "Reddit",
        packageName = "com.reddit.frontpage",
        // APKMirror only ships Reddit as split bundles.
        apkFileType = ApkFileType.APKM,
        appIconColor = 0xFF4500,
        signatures = setOf("970b91143813b4c9d5f3634f672c9fcaa5621b4efaaedafd6c235cbbb869736f"),
        // Reddit is obfuscated, and the hooks find its bar by shape and by what its classes print. On another
        // build they stop the patch run instead of hooking something that only looks the same, so there's no
        // "any version" target. The versions that Morphe Patches call experimental are that here too.
        targets = listOf(
            target("2026.49.0"),
            // Its arm64 bundle is made for Android 12L and newer, those of the others for Android 10 and newer.
            AppTarget(
                version = "2026.40.0",
                minSdk = 32,
            ),
            target("2026.52.0", isExperimental = true),
            target("2026.51.0", isExperimental = true),
            target("2026.50.0", isExperimental = true),
            // These four patch and start, but stop at the sign-in screen without an account: the bar itself
            // hasn't been seen on them yet.
            target("2026.48.0", isExperimental = true),
            target("2026.47.0", isExperimental = true),
            target("2026.46.0", isExperimental = true),
            target("2026.45.0", isExperimental = true),
        ),
    )

    private fun target(version: String, isExperimental: Boolean = false) = AppTarget(version = version, minSdk = 29, isExperimental = isExperimental)
}
