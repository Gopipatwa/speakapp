plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.scripted"
}

dependencies {
    implementation(project(":core:stt"))
    implementation(project(":core:tts"))
    implementation(project(":core:permissions"))
    implementation(project(":data:scenarios"))
    implementation(project(":data:settings"))
}
