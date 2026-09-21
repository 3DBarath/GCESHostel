# Keep annotations
-keepattributes *Annotation*
-keepattributes Signature

# Kotlin metadata
-keep class kotlin.Metadata { *; }

# Retrofit interfaces
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# Serializable models
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}

# Hilt entry
-keep class com.barath.gceshostel.HostelApp { *; }

# Stacktrace readability
-keepattributes SourceFile,LineNumberTable

#-dontwarn okhttp3.**
#-dontwarn okio.**
#-dontwarn retrofit2.**
#-dontwarn kotlinx.coroutines.**

# Keep Jetpack Compose Autofill and Semantics classes to prevent R8 from stripping/obfuscating them in release builds
-keep class androidx.compose.ui.autofill.** { *; }
-keep class androidx.compose.ui.semantics.** { *; }
-keep class androidx.compose.foundation.text.** { *; }
-keepattributes RuntimeVisibleAnnotations,EnclosingMethod,InnerClasses

# Jakarta Validation annotations are used on DTOs in the :common module (compileOnly dependency).
# They're compile-time markers for server-side validation and aren't needed at runtime on Android.
-dontwarn jakarta.validation.constraints.Email
-dontwarn jakarta.validation.constraints.NotBlank
-dontwarn jakarta.validation.constraints.NotNull
-dontwarn jakarta.validation.constraints.Positive
-dontwarn jakarta.validation.constraints.Size

# Jackson annotations are used on shared DTOs in :common module for server-side Jackson serialization.
-dontwarn com.fasterxml.jackson.annotation.**

