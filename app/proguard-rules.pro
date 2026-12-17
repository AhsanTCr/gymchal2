# ProGuard rules for GymChal (ApexPulse) release builds
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Preserve @androidx.annotation.Keep classes & members
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
    @androidx.annotation.Keep <init>(...);
}

# Keep MainActivity & WorkManager / Room / App Startup Entrypoints
-keep public class com.example.MainActivity { *; }
-keep public class com.example.services.SmartReminderWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * implements androidx.startup.Initializer {
    public <init>();
    *;
}
-keep class androidx.room.RoomDatabase {
    public <init>();
}
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
    <methods>;
}
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class androidx.work.impl.WorkDatabase_Impl$* { *; }
-keep class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }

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

# Credential Manager & Google Identity & Play Services Auth
-keep class androidx.credentials.** { *; }
-keep class androidx.credentials.playservices.** { *; }
-keep public class androidx.credentials.playservices.CredentialProviderPlayServicesImpl { *; }
-keep public class androidx.credentials.playservices.CredentialProviderMetadataHolder { *; }
-keep public class androidx.credentials.playservices.HiddenActivity { *; }
-keep public class androidx.credentials.playservices.IdentityCredentialApiHiddenActivity { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.android.gms.common.** { *; }

# Coroutines ServiceLoader safety
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { *; }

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

# AndroidX Security Crypto / Tink
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**

# Strip verbose/debug logging from release APKs
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

