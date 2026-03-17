# Add project specific ProGuard rules here.

# DJI SDK
-keepclassmembers class dji.** { *; }
-keep class dji.** { *; }
-keep class com.dji.** { *; }

# Retrofit
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn kotlin.Unit
-dontwarn retrofit2.KotlinExtensions
-dontwarn retrofit2.KotlinExtensions$*

# Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.dronebridge.app.network.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
