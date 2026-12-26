# FocusGate ProGuard / R8 rules

# Keep line numbers for readable crash reports, and hide the original source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Hilt / Dagger generated components
-dontwarn dagger.hilt.**
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.focusgate.** {
    *** Companion;
}
-keepclasseswithmembers class com.focusgate.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.focusgate.**$$serializer { *; }

# Accessibility service / detectors are instantiated reflectively by the framework
-keep class com.focusgate.service.** { *; }
-keep class com.focusgate.domain.detector.** { *; }

# WorkManager workers
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Tink (Android Keystore backing) is optional - only referenced when available
-dontwarn com.google.crypto.tink.**
