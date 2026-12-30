# Keep Firebase & Compose classes safe during R8 minification
-keepattributes Signature, *Annotation*
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
