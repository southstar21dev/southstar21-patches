package app.southstar21.patches.x.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Constants {
    val COMPATIBILITY_X = Compatibility(
        name = "X",
        packageName = "com.twitter.android",
        // APKMirror only ships X as split bundles.
        apkFileType = ApkFileType.APKM,
        appIconColor = 0x000000,
        targets = listOf(
            // Only these versions are offered. X is obfuscated all through, and the hooks find its bar by
            // shape and by what its classes print. On another build they stop the patch run instead
            // of hooking something that only looks the same, so there's no "any version" target.
            // All of them run from Android 9 in one of the bundles APKMirror has of them; others start later.
            AppTarget(
                version = "12.54.3-prod.01",
                minSdk = 28,
            ),
            AppTarget(
                version = "12.54.2-prod.01",
                minSdk = 28,
            ),
            // The newest version Piko 3.13 knows; 12.54 needs Piko 3.14.
            AppTarget(
                version = "12.53.0-prod.01",
                minSdk = 28,
            ),
        ),
    )
}
