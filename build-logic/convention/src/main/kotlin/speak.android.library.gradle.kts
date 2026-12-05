import com.android.build.api.dsl.LibraryExtension

plugins {
    id("com.android.library")
    id("speak.lint")
}

extensions.configure<LibraryExtension> {
    compileSdk { version = release(catalog.int("compileSdk")) { minorApiLevel = catalog.int("compileSdkMinor") } }
    defaultConfig {
        minSdk = catalog.int("minSdk")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

configureKotlin()

dependencies {
    "testImplementation"(catalog.lib("junit"))
    "testImplementation"(catalog.lib("kotlinx-coroutines-test"))
}
