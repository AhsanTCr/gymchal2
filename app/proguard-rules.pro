# ProGuard rules for GymChal (ApexPulse) release builds
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Keep all app models, databases, remote control configs, and services
-keep class com.example.database.** { *; }
-keepclassmembers class com.example.database.** { *; }

-keep class com.example.remote.** { *; }
-keepclassmembers class com.example.remote.** { *; }

-keep class com.example.updater.** { *; }
-keepclassmembers class com.example.updater.** { *; }

-keep class com.example.services.** { *; }
-keepclassmembers class com.example.services.** { *; }

-keep class com.example.models.** { *; }
-keepclassmembers class com.example.models.** { *; }

# Firebase Core & Firestore
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }

-keep class com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}

# Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# OkHttp & Networking
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-dontwarn okhttp3.internal.platform.**
-dontwarn okhttp3.internal.tls.**

# Kotlinx Serialization & Companions
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}
-keepclassmembers class **$Companion {
    public *;
}
