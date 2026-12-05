plugins {
    id("org.jetbrains.kotlin.jvm")
    id("speak.lint")
}

extensions.configure<JavaPluginExtension> {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

configureKotlin()

dependencies {
    "testImplementation"(catalog.lib("junit"))
}
