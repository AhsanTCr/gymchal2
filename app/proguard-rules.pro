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

# Keep Kotlin metadata and annotations used by Firestore & Compose
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Firestore document models serialized/deserialized via reflection
-keepclassmembers class com.example.database.** {
    *;
}
-keep class com.example.database.** {
    *;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * {
    *;
}

# Firebase Core Component Registrars
-keep class com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}

# Firebase AI Logic, Ktor & Kotlinx Serialization (Gemini / Sonnet 5.5 engine)
-keep class com.google.firebase.ai.** { *; }
-dontwarn com.google.firebase.ai.**

-keep class io.ktor.** { *; }
-dontwarn io.ktor.**

-keepclassmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}
-keepclassmembers class **$Companion {
    public *;
}
