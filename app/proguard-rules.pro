# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.unfollowlens.app.**$$serializer { *; }
-keepclassmembers class com.unfollowlens.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.unfollowlens.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
