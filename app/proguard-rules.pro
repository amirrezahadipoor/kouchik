-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# kotlinx.serialization keeps generated serializers reachable
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class ir.kuchik.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ir.kuchik.core.model.**$$serializer { *; }
-keepclassmembers class ir.kuchik.core.model.** { *** Companion; }

# Room generates implementations and reads entities reflectively
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class *

# WorkManager instantiates workers by class name — keep every one of them, not just the
# two we happen to know about today.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class * extends androidx.work.CoroutineWorker { <init>(...); }

# WorkManager instantiates workers and receivers by class name
-keep class ir.kuchik.core.data.VideoExportWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class ir.kuchik.core.data.FolderWatchWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class ir.kuchik.core.data.CancelExportReceiver { *; }

# Media3 / Compose internals only warn
-dontwarn androidx.media3.**
-dontwarn androidx.compose.**
-dontwarn org.jetbrains.annotations.**

# Nothing sensitive is logged in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
