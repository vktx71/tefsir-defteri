plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvmToolchain(21)

    android {
        namespace = "com.vktx71.tefsirdefteri.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        androidResources { enable = true }
        withHostTest { }
    }

    // Masaüstü hedefi: ortak çekirdeğin hızlı JVM testleri ve ileride
    // Windows/Linux sürümü için temel
    jvm("masaustu")

    sourceSets {
        all {
            languageSettings.optIn("kotlin.uuid.ExperimentalUuidApi")
            languageSettings.optIn("kotlin.time.ExperimentalTime")
        }
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            implementation(libs.compose.components.resources)
            api(libs.compose.material.icons.extended)
            api(libs.kotlinx.serialization.json)
            api(libs.okio)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.ktor.client.core)
            implementation(libs.ksoup)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.activity.compose)
        }
        val masaustuMain by getting {
            dependencies {
                implementation(libs.ktor.client.okhttp)
                // Harici araç gerektirmeyen PDF üretimi (masaüstü ve komut satırı)
                implementation(libs.openhtmltopdf.pdfbox)
                implementation(libs.openhtmltopdf.rtl)
                implementation(libs.jsoup)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.okio.fakefilesystem)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

compose.resources {
    // Masaüstü uygulaması da aynı metin kaynaklarını kullanır
    publicResClass = true
    packageOfResClass = "com.vktx71.tefsirdefteri.kaynaklar"
}
