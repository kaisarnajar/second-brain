# R8 rules for Second Brain. ML Kit, Room, Hilt, WorkManager and Compose bring their own rules.

# LiteRT-LM (Gemma and EmbeddingGemma) ships no rules, and its native library finds its Java
# classes, fields and callbacks by name. Keep the whole runtime as it is.
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.ai.edge.litert.** { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Keep line numbers in crash reports readable, without the original file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
