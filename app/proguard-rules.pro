# Preserve readable stack traces for release diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature

# --- kotlinx.serialization (@Serializable models & .sp JSON compatibility) ---
-keep,allowobfuscation,allowshrinking class kotlinx.serialization.internal.SerializationConstructorMarker

# Keep persisted domain models, .sp backup schema fields, synthetic constructors, and serializers intact
-keep @kotlinx.serialization.Serializable class com.sunami.supersearch.model.** {
    *;
}
-keep @kotlinx.serialization.Serializable class com.sunami.supersearch.util.** {
    *;
}
-keepclassmembers class com.sunami.supersearch.model.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.sunami.supersearch.util.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.sunami.supersearch.model.**$$serializer {
    *;
}
-keepclassmembers class com.sunami.supersearch.util.**$$serializer {
    *;
}
-keepclassmembers enum com.sunami.supersearch.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

# --- pinyin4j (loads /pinyindb/*.txt via ResourceHelper.class.getResourceAsStream; shake unused Gwoyeu/Sparta XML classes) ---
-keep class net.sourceforge.pinyin4j.PinyinHelper {
    public static java.lang.String[] toHanyuPinyinStringArray(char, net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat);
}
-keep class net.sourceforge.pinyin4j.ResourceHelper { *; }
-keep class net.sourceforge.pinyin4j.ChineseToPinyinResource* { *; }
-keep class net.sourceforge.pinyin4j.multipinyin.** { *; }
-keep class net.sourceforge.pinyin4j.format.** { *; }
-dontwarn net.sourceforge.pinyin4j.**
-dontwarn com.hp.hpl.sparta.**

# --- exp4j (mathematical expression evaluator) ---
-keep,allowshrinking,allowoptimization class net.objecthunter.exp4j.** { *; }

# --- CameraX (reflective Camera2Config provider & device Quirks) ---
-keep public class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-keep,allowshrinking class ** extends androidx.camera.core.impl.Quirk {
    <init>();
}
-keep class androidx.camera.view.PreviewView { *; }

# --- ML Kit & Firebase ComponentDiscovery (R8 full-mode <init>() preservation) ---
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
    public java.util.List getComponents();
}
-keep class com.google.android.apps.common.proguard.UsedBy*
-keep @com.google.android.apps.common.proguard.UsedBy* class * {
    <init>();
}
-keepclassmembers class * {
    @com.google.android.apps.common.proguard.UsedBy* *;
}
-keep @com.google.android.gms.common.annotation.KeepName class * {
    <init>();
}
-keepclassmembers class * {
    @com.google.android.gms.common.annotation.KeepName *;
}
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
