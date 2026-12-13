# Mplay R8 / ProGuard keep rules

# Keep native JNI bindings for TagLib audio metadata & lyrics editing
-keep class io.github.kyant0.taglib.** { *; }

# Keep Kotlinx Serialization route objects & serializers used by Navigation Compose
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class com.example.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.ui.navigation.**$$serializer { *; }

# Keep Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.db.** { *; }

# Keep PlaybackService entry point
-keep class com.example.player.PlaybackService { *; }

# Preserve readable line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
