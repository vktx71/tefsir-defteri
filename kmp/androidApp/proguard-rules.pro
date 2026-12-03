# kotlinx.serialization: üretilen serileştiriciler korunur
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.vktx71.tefsirdefteri.** {
    *** Companion;
}
-keepclasseswithmembers class com.vktx71.tefsirdefteri.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# WebView PDF üretimi: android.print paketindeki köprü sınıfı, yazdırma
# geri çağrılarının paket-özel (SDK dışı) yapıcılarını kullanır. Kural
# yalnız R8'in köprüyü ve iç sınıflarını başka pakete taşımasını ya da
# yeniden adlandırmasını önler; Android'in bu yapıcılara çalışma zamanı
# erişim kararını değiştiremez. Erişim köprüde yansıma ile denetlenir,
# kapalıysa PDF açıklayıcı hatayla biter (PdfYazdirmaKoprusu belgesi).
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
