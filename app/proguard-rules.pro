# Preserve kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.eatsoon.app.data.backup.**$$serializer { *; }
-keepclassmembers class com.eatsoon.app.data.backup.** { *** Companion; }
-keepclasseswithmembers class com.eatsoon.app.data.backup.** { kotlinx.serialization.KSerializer serializer(...); }
