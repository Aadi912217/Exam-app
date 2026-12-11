# CadrePrep Release R8 / ProGuard Configuration

# Preserve obfuscated line numbers for crash triage without leaking local source paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations and Kotlin metadata required by serialization / Navigation Compose
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# kotlinx.serialization (Navigation routes, Sync payloads, Content packs, AI JSON plans)
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.azanahmed.cadreprep.**$$serializer { *; }
-keepclassmembers class com.azanahmed.cadreprep.** {
    *** Companion;
}
-keepclasseswithmembers class com.azanahmed.cadreprep.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.azanahmed.cadreprep.** { *; }

# Room entities, DAOs, database & migrations
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# WorkManager workers invoked via reflection
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(...);
}

# Credential Manager / Google Identity / OkHttp optional platform warnings
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

