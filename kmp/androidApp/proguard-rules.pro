# kotlinx.serialization: üretilen serileştiriciler korunur
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.vktx71.tefsirdefteri.** {
    *** Companion;
}
-keepclasseswithmembers class com.vktx71.tefsirdefteri.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WebView PDF üretimi: android.print paketindeki köprü sınıfı paket-özel yapıcıları kullanır
-keep class android.print.PdfYazdirmaKoprusu { *; }
-keep class android.print.PdfYazdirmaKoprusu$* { *; }
-dontwarn android.print.**
