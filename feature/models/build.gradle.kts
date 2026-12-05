plugins {
    id("speak.android.feature")
}

android {
    namespace = "com.speakpractice.feature.models"
}

dependencies {
    implementation(project(":core:audio"))
    implementation(project(":core:llm"))
    implementation(project(":data:models"))
    implementation(project(":data:settings"))
    implementation(libs.androidx.activity.compose)
}
