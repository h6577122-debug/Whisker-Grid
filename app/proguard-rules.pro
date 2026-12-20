# Whisker Grid R8 / ProGuard rules (W2)

# Preserve line numbers for readable crash reports without exposing file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room database entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Google Mobile Ads & User Messaging Platform (UMP)
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.ump.**

# Unity Ads SDK
-keepattributes JavascriptInterface
-keep class com.unity3d.ads.** { *; }
-keep class com.unity3d.services.** { *; }
-dontwarn com.unity3d.services.**

# Kotlin coroutines
-dontwarn kotlinx.coroutines.**
