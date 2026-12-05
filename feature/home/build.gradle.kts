plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.home"
}

dependencies {
    implementation(project(":data:scenarios"))
    implementation(project(":data:settings"))
}
