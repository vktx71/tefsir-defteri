import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// İmza bilgileri depoya girmeyen dosyadan okunur; içerik loga basılmaz
val imzaDosyasi = rootProject.file("signing/tefsir-defteri-signing.properties")
val imza = Properties().apply {
    if (imzaDosyasi.isFile) imzaDosyasi.inputStream().use { load(it) }
}

fun imzaDegeri(anahtar: String): String? = imza.getProperty(anahtar)?.trim()?.takeIf { it.isNotEmpty() }

// Göreli yol imza klasörüne göre çözülür. Mutlak yol bu makinede yoksa
// (ana makinenin yolu container'da geçmez) aynı adlı dosya imza klasöründe aranır.
fun anahtarDeposu(deger: String): File {
    val f = File(deger)
    if (!f.isAbsolute) return File(imzaDosyasi.parentFile, deger)
    if (f.isFile) return f
    return File(imzaDosyasi.parentFile, f.name)
}

android {
    namespace = "com.vktx71.tefsirdefteri"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.vktx71.tefsirdefteri"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Sürüm gradle.properties'ten; kod: ana*10000 + ara*100 + yama (0.17.1 -> 1701)
        val surum = providers.gradleProperty("tefsirdefteri.surum").get()
        val (ana, ara, yama) = surum.split('.', '-').take(3).map { it.toIntOrNull() ?: 0 }.let { it + List(3 - it.size) { 0 } }
        versionCode = ana * 10000 + ara * 100 + yama
        versionName = surum
    }

    signingConfigs {
        create("release") {
            val depo = imzaDegeri("storeFile")
            if (depo != null) {
                storeFile = anahtarDeposu(depo)
                storePassword = imzaDegeri("storePassword")
                keyAlias = imzaDegeri("keyAlias")
                keyPassword = imzaDegeri("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (imzaDegeri("storeFile") != null) signingConfigs.getByName("release") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

// Release derlemesi imzasız APK üretmesin: imza dosyası yoksa açıkça dur
val imzaHazir = imzaDegeri("storeFile") != null
tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    val hazir = imzaHazir
    doFirst {
        check(hazir) { "İmza dosyası bulunamadı: kmp/signing/tefsir-defteri-signing.properties" }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.material3)
}
