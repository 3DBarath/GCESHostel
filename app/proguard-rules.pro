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
