plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.feedback"
}

dependencies {
    implementation(project(":data:settings"))
}
