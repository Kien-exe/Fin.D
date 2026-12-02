# Proguard rules for Fin.D Mobile Banking App
-keep class com.haitech.find.** { *; }

# TFLite interpreter + model (Sprint 5 Dev B — MobileFaceNet embedding)
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# ML Kit Face Detection
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Firebase / Play Services serialization
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * {
    @com.google.firebase.database.annotations.* <fields>;
}
-dontwarn com.google.firebase.**
