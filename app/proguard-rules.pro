# Add project specific ProGuard rules here.
# By default, the flags in this file are applied to all build variants.

# Keep data classes for Room
-keepclassmembers class * {
    @androidx.room.* <fields>;
}

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# GeckoView — JNI bridge uses reflection, full package must survive R8
# Source: bugzilla.mozilla.org/show_bug.cgi?id=1567232
-keep class org.mozilla.geckoview.** { *; }
-keep interface org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.geckoview.**

# ConnectSDK — uses Class.forName() for device protocol discovery (legacy open-source)
-keep class com.connectsdk.** { *; }
-keep interface com.connectsdk.** { *; }
-dontwarn com.connectsdk.**

# jcifs-ng — SMB JNI/reflection for NAS communication
-keep class jcifs.** { *; }
-dontwarn jcifs.**

# jcifs-ng transitive dependencies (snakeyaml, slf4j, eddsa) — not available on Android
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.FeatureDescriptor
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor
-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn sun.security.x509.X509Key

# NanoHTTPD — pure Java HTTP server (local proxy server)
-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

# Gson — Spotify stub and data deserialization use reflection
-keep class com.google.gson.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Kotlin Serialization — navigation routes use @Serializable, R8 strips the companion serializer
-keepclassmembers @kotlinx.serialization.Serializable class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.aircast.ui.navigation.**$$serializer { *; }
-keep class com.aircast.ui.navigation.** { *; }

# Kotlin reflection — required by coroutines and serialization
-keepattributes RuntimeVisibleAnnotations
-keepattributes AnnotationDefault

# Preserve source file names and line numbers in crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
