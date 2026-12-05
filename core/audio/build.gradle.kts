plugins {
    id("speak.android.library")
    id("speak.hilt")
}

android {
    namespace = "com.speakpractice.core.audio"
}

dependencies {
    api(libs.kotlinx.coroutines.android)
    implementation(libs.sherpa.onnx)
}
