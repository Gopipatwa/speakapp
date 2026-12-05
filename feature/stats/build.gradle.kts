plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.stats"
}

dependencies {
    implementation(project(":data:settings"))
    implementation(project(":data:models"))
}
