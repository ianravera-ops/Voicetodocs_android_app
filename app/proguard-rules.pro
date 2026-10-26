# Release minify is on. Do not keep the whole app; that would undo R8.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,Signature,EnclosingMethod

# kotlinx.serialization looks up generated serializers on app models.
-keepclassmembers class com.voicetodocs.cos.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.voicetodocs.cos.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if class com.voicetodocs.cos.data.**$$serializer
-keep class com.voicetodocs.cos.data.**$$serializer { *; }

# Drop verbose logs from release. There are no Log calls today; this stays if one is added.
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
