plugins {
    id("speak.android.library")
    id("speak.hilt")
}

android {
    namespace = "com.speakpractice.core.stt"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:audio"))
    implementation(project(":data:models"))
    implementation(project(":data:settings"))
    implementation(libs.sherpa.onnx)
}
