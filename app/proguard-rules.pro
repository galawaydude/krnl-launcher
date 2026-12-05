# Keep launcher classes clean for R8 optimization while preserving stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve DataStore preferences & Kotlin coroutines internals
-keep class androidx.datastore.** { *; }
-dontwarn kotlinx.coroutines.**
