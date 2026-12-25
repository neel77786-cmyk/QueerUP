# QueerUp Release ProGuard & R8 Keep Rules

# Disable aggressive code optimization that breaks JNI, Coroutines, and Compose
-dontoptimize

# Keep all App package classes, methods, fields, ViewModels, UI screens, and Utils
-keep class com.neel.UpQueer.** { *; }
-keepclassmembers class com.neel.UpQueer.** { *; }

# Keep Annotations & Kotlin Metadata
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-keep class kotlin.Metadata { *; }

# Kotlin Coroutines & Flow
-keep class kotlinx.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.android.HandlerDispatcher {
    <init>(...);
}
-dontwarn kotlinx.coroutines.**

# Jetpack Compose & Navigation & Lifecycle & DataStore
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**
-keep class androidx.navigation.** { *; }
-keep class androidx.lifecycle.** { *; }
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

# WebRTC & LiveKit Native JNI + Reflection Keep Rules
-keep class org.webrtc.** { *; }
-keepclassmembers class org.webrtc.** { *; }
-keepclasseswithmembernames class org.webrtc.** { native <methods>; }
-keep class livekit.org.webrtc.** { *; }
-keepclassmembers class livekit.org.webrtc.** { *; }
-keepclasseswithmembernames class livekit.org.webrtc.** { native <methods>; }
-keep class io.livekit.android.** { *; }
-keepclassmembers class io.livekit.android.** { *; }
-dontwarn io.livekit.android.**
-dontwarn org.webrtc.**

# Firebase & Google Play Services / Auth / Credential Manager / Location
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-keep class com.google.android.gms.** { *; }
-keepclassmembers class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class androidx.credentials.** { *; }
-dontwarn androidx.credentials.**
-keep class com.google.android.libraries.identity.googleid.** { *; }

# AdMob & NativeAdView / Mediation
-keep class com.google.android.gms.ads.** { *; }
-keepclassmembers class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }
-keepclassmembers class * extends com.google.android.gms.ads.mediation.MediationAdapter { *; }

# Networking, JSON & Serialization (LiveKit / OkHttp / Gson / Kotlinx)
-keep class com.google.gson.** { *; }
-keep class kotlinx.serialization.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Coil Keep Rules
-keep class coil.** { *; }
-dontwarn coil.**
