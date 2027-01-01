# Keep Kotlinx serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.abbas.jarvis.**$$serializer { *; }
-keepclassmembers class com.abbas.jarvis.** {
    *** Companion;
}
-keepclasseswithmembers class com.abbas.jarvis.** {
    kotlinx.serialization.KSerializer serializer(...);
}
