# QueerUp Release ProGuard & R8 Keep Rules

# WebRTC & LiveKit Native JNI + Reflection Keep Rules
-keep class org.webrtc.** { *; }
-keepclasseswithmembernames class org.webrtc.** { native <methods>; }
-keep class livekit.org.webrtc.** { *; }
-keepclasseswithmembernames class livekit.org.webrtc.** { native <methods>; }
-keep class io.livekit.android.** { *; }

# Data Models & Keep Annotations (Firestore & Reflection safety)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-keep class com.neel.UpQueer.data.** { *; }

# Firebase SDK Keep Rules
-keep class com.google.firebase.** { *; }

# Coil Keep Rules
-keep class coil.** { *; }
