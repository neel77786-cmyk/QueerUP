# QueerUp Release ProGuard & R8 Keep Rules

# App classes used across reflection, Compose, Ads, Auth, and Calls
-keep class com.neel.UpQueer.data.** { *; }
-keep class com.neel.UpQueer.ads.** { *; }
-keep class com.neel.UpQueer.auth.** { *; }
-keep class com.neel.UpQueer.call.** { *; }

# Keep Annotations & Kotlin Metadata
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

# WebRTC & LiveKit Native JNI + Reflection Keep Rules
-keep class org.webrtc.** { *; }
-keepclasseswithmembernames class org.webrtc.** { native <methods>; }
-keep class livekit.org.webrtc.** { *; }
-keepclasseswithmembernames class livekit.org.webrtc.** { native <methods>; }
-keep class io.livekit.android.** { *; }

# Firebase & Google Play Services / Auth / Credential Manager
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# AdMob & NativeAdView / Mediation
-keep public class com.google.android.gms.ads.** { public *; }
-keep public class com.google.ads.** { public *; }
-keepclassmembers class * extends com.google.android.gms.ads.mediation.MediationAdapter { *; }

# Networking, JSON & Serialization (LiveKit / OkHttp / Gson / Kotlinx)
-keepattributes Exceptions,InnerClasses,Signature,Deprecated,SourceFile,LineNumberTable,*Annotation*,EnclosingMethod
-keep class com.google.gson.** { *; }
-keep class kotlinx.serialization.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# Coil Keep Rules
-keep class coil.** { *; }
