# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.mrsnowman.blankcloud.** {
    *** Companion;
}
-keepclasseswithmembers class com.mrsnowman.blankcloud.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# NewPipeExtractor (Rhino, jsoup, nanojson)
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.**
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn org.jspecify.**
-dontwarn com.google.re2j.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
