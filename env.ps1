# Dot-source this before building:  . D:\speakapp\env.ps1
$env:JAVA_HOME          = 'D:\android-toolchain\jdk-25'
$env:ANDROID_HOME       = 'D:\android-toolchain\android-sdk'
$env:ANDROID_SDK_ROOT   = $env:ANDROID_HOME
$env:ANDROID_USER_HOME  = 'D:\android-toolchain\android-user-home'
$env:GRADLE_USER_HOME   = 'D:\android-toolchain\gradle-home'
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\cmdline-tools\latest\bin;$env:ANDROID_HOME\platform-tools;D:\android-toolchain\gradle-9.9.3\bin;$env:Path"
