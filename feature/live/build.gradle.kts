plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.live"
}

dependencies {
    implementation(project(":core:audio"))
    implementation(project(":core:stt"))
    implementation(project(":core:tts"))
    implementation(project(":core:llm"))
    implementation(project(":core:permissions"))
    implementation(project(":data:models"))
    implementation(project(":data:settings"))
}
