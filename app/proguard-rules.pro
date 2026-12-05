# Native speech and chat runtimes are called from JNI by class and member name.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# kotlinx.serialization: scenario and model catalog classes.
-keepclassmembers @kotlinx.serialization.Serializable class com.speakpractice.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.speakpractice.**$$serializer { *; }

# commons-compress optional codecs we do not use.
-dontwarn org.apache.commons.compress.**
-dontwarn org.tukaani.xz.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.objectweb.asm.**
