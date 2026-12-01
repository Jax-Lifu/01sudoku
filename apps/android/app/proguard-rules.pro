# Keep JNI bridge class and native methods intact
-keep class com.flytech.sudoku.nativebridge.SudokuNativeBridge {
    native <methods>;
}

# Keep Kotlinx Serialization models, sealed subclasses, and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.flytech.sudoku.model.** { *; }
-keep,includedescriptorclasses class com.flytech.sudoku.model.**$$serializer { *; }
-keepclassmembers class com.flytech.sudoku.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.flytech.sudoku.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Strip verbose debug/info logging in Release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
