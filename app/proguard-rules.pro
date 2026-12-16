# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Type-safe navigation looks up enum route arguments with Class.forName() on their serial
# name, which is the original class name. Without these rules the release build renames the
# classes and crashes when the NavHost is created. Only the names are kept; R8 may still
# shrink and optimize the rest.
-keepnames class com.practicum.golddigger.domain.model.MetalType
-keepnames class com.practicum.golddigger.domain.model.CurrencyCode
