import com.android.build.api.dsl.ApplicationExtension

plugins {
    id("com.android.application")
    id("speak.android.compose")
    id("speak.hilt")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("speak.lint")
}

extensions.configure<ApplicationExtension> {
    compileSdk { version = release(catalog.int("compileSdk")) { minorApiLevel = catalog.int("compileSdkMinor") } }
    defaultConfig {
        minSdk = catalog.int("minSdk")
        targetSdk = catalog.int("targetSdk")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += "arm64-v8a" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

configureKotlin()

dependencies {
    "testImplementation"(catalog.lib("junit"))
}
