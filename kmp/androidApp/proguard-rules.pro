# kotlinx.serialization: üretilen serileştiriciler korunur
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.vktx71.tefsirdefteri.** {
    *** Companion;
}
-keepclasseswithmembers class com.vktx71.tefsirdefteri.** {
    kotlinx.serialization.KSerializer serializer(...);
}
