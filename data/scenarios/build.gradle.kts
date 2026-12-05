plugins {
    id("speak.android.library")
    id("speak.hilt")
    id("speak.kotlin.serialization")
}

android {
    namespace = "com.speakpractice.data.scenarios"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
}

// Unit tests validate every real scenario file in content/scenarios.
tasks.withType<Test>().configureEach {
    systemProperty("scenarios.dir", rootProject.layout.projectDirectory.dir("content/scenarios").asFile.path)
}
