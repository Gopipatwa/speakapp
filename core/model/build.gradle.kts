plugins {
    id("speak.jvm.library")
    id("speak.kotlin.serialization")
}

dependencies {
    api(libs.kotlinx.serialization.json)
}
