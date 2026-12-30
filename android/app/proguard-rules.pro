# Preserve readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room databases, entities, DAOs, and generated *_Impl classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.chesstrainer.app.data.** { *; }
-keep class **.*_Impl { *; }
-keep class androidx.room.** { *; }

# AppCompat per-app locale persistence metadata service
-keep class androidx.appcompat.app.AppLocalesMetadataHolderService { *; }

# ViewModels & Lifecycle factories
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# UCI Engine, Chess core, Analysis, and Training models
-keep class com.chesstrainer.app.engine.** { *; }
-keep class com.chesstrainer.app.chess.** { *; }
-keep class com.chesstrainer.app.analysis.** { *; }
-keep class com.chesstrainer.app.training.** { *; }

# Keep enum values/valueOf (used by Room string converters & UI pickers)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Kotlin metadata / coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn kotlinx.coroutines.**
