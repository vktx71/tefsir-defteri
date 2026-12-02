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

# Ağ katmanı (Ktor + OkHttp). OkHttp ve Ktor kendi tüketici kurallarını
# getirir; aşağıdakiler ServiceLoader ile bulunan ve yansımayla yüklenen
# parçaların R8 tarafından silinmemesi için ek güvencedir.
-keep class io.ktor.client.engine.okhttp.OkHttpEngineContainer { *; }
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }
-keepnames class io.ktor.** { *; }
-keepnames class okhttp3.** { *; }
-dontwarn org.slf4j.**
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
