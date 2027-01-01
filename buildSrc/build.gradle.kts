plugins {
    `kotlin-dsl`
}

dependencies {
    testImplementation(libs.junit)
}

// The translations' test reads the language files and each app's texts.
tasks.test {
    inputs.dir("../i18n").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files(fileTree("../extensions") { include("*/build.gradle.kts", "*/src/**/*.java") })
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
