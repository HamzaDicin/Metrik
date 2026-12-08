# Keep kotlinx.serialization metadata for type-safe navigation routes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.metrik.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.metrik.**$$serializer { *; }

# Navigation routes and saved calculator forms are looked up through their
# generated serializers at run time: keep them whole (they are tiny).
-keep class com.metrik.app.navigation.** { *; }
-keep class com.metrik.app.ui.calculators.form.FormState { *; }
-keep class com.metrik.app.ui.calculators.form.FormState$* { *; }

# Stack traces from the field stay readable with the mapping file (build/outputs/mapping).
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
