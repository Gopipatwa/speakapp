plugins {
    id("speak.android.library")
    id("speak.hilt")
}

android {
    namespace = "com.speakpractice.core.llm"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":data:models"))
    implementation(libs.litertlm.android)
    implementation(libs.kotlinx.coroutines.android)
}
