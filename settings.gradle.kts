pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

// sherpa-onnx is published only as a GitHub release AAR, not on Maven Central.
// Fetch it once into a local Maven folder (git-ignored) and verify its checksum.
run {
    // Stay on 1.13.x: 2.x removed the built-in espeak-ng step, so Piper voices produce no audio there.
    val version = "1.13.8"
    val sha256 = "633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96"
    val dir = file("third_party/maven/com/k2fsa/sherpa/sherpa-onnx/$version")
    val aar = File(dir, "sherpa-onnx-$version.aar")
    if (!aar.exists()) {
        dir.mkdirs()
        val url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v$version/sherpa-onnx-$version.aar"
        logger.lifecycle("Downloading $url")
        java.net.URI(url).toURL().openStream().use { input -> aar.outputStream().use { input.copyTo(it) } }
    }
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val actual = digest.digest(aar.readBytes()).joinToString("") { "%02x".format(it) }
    check(actual == sha256) { "sherpa-onnx AAR checksum mismatch: $actual" }
    File(dir, "sherpa-onnx-$version.pom").writeText(
        """
        <?xml version="1.0" encoding="UTF-8"?>
        <project xmlns="http://maven.apache.org/POM/4.0.0">
          <modelVersion>4.0.0</modelVersion>
          <groupId>com.k2fsa.sherpa</groupId>
          <artifactId>sherpa-onnx</artifactId>
          <version>$version</version>
          <packaging>aar</packaging>
        </project>
        """.trimIndent(),
    )
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("third_party/maven")
            content { includeGroup("com.k2fsa.sherpa") }
        }
    }
}

rootProject.name = "speakapp"

include(":app")
include(":core:model", ":core:design", ":core:audio", ":core:stt", ":core:tts", ":core:llm", ":core:permissions")
include(":data:scenarios", ":data:settings", ":data:models")
include(
    ":feature:onboarding",
    ":feature:home",
    ":feature:scripted",
    ":feature:live",
    ":feature:models",
    ":feature:settings",
    ":feature:feedback",
    ":feature:stats",
)
