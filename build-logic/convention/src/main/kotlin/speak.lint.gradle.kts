plugins {
    id("org.jlleitschuh.gradle.ktlint")
}

configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
    version.set(catalog.findVersion("ktlint").get().requiredVersion)
    android.set(true)
    filter {
        exclude { it.file.path.contains("build${File.separator}generated") }
    }
}
