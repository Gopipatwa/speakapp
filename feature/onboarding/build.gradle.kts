plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.onboarding"
}

dependencies {
    implementation(project(":core:permissions"))
    implementation(project(":core:tts"))
    implementation(project(":data:models"))
    implementation(project(":data:settings"))
}
