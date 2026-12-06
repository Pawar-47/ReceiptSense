# ReceiptSense release rules.

# Room generates code that reads entity fields and enum constants by reflection.
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.room.RoomDatabase
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.receiptsense.**$$serializer { *; }
-keepclassmembers class com.receiptsense.** {
    *** Companion;
}
-keepclasseswithmembers class com.receiptsense.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Hilt keeps generated code through its own consumer rules.
# Google Play Billing keeps its own callback interfaces.

# ML Kit
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text** { *; }

# The libraries probe optional integrations that are not on the classpath: ML Kit looks
# for Play Core, and some of them reference annotations they do not ship. Without these
# rules R8 fails the release build on missing classes rather than dropping the probes.
-dontwarn com.google.android.play.core.**
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.**
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**


