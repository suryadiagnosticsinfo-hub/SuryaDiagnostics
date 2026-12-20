# R8 / ProGuard Keep Rules for Surya Diagnostics

# Keep Room Database Entities & DAOs
-keep class com.surya.diagnostics.data.** { *; }
-dontwarn com.surya.diagnostics.data.**

# Keep Security & Auth models
-keep class com.surya.diagnostics.security.** { *; }

# Keep ZXing and Barcode classes
-keep class com.google.zxing.** { *; }

# Keep Firebase & Firestore
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Keep MLKit Text Recognition & Barcode
-keep class com.google.mlkit.** { *; }

# OkHttp & Network
-dontwarn okhttp3.**
-dontwarn okio.**
