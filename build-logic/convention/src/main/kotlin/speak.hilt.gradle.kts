plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

// Hilt 2.61 ships kotlin-metadata-jvm 2.4, which cannot read Kotlin 2.5 class metadata.
// Force the reader that matches our Kotlin version on every classpath (ksp, hiltJavaCompile, etc.).
val kotlinVersion: String = catalog.findVersion("kotlin").get().requiredVersion
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
            useVersion(kotlinVersion)
            because("Kotlin $kotlinVersion metadata support for Hilt")
        }
    }
}

dependencies {
    "implementation"(catalog.lib("hilt-android"))
    "ksp"(catalog.lib("hilt-compiler"))
}
