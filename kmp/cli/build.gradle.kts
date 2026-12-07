plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

dependencies {
    // Ortak çekirdeğin masaüstü (jvm "masaustu") varyantı
    implementation(project(":shared"))
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlin.test)
}

application {
    mainClass = "com.vktx71.tefsirdefteri.cli.MainKt"
    applicationName = "tefsir-defteri"
    // Kapak çizimi AWT ile yapılır; komut satırında pencere açılmaz
    applicationDefaultJvmArgs = listOf(
        "-Djava.awt.headless=true",
        "-Dfile.encoding=UTF-8",
        "-Dstdout.encoding=UTF-8",
        "-Dstderr.encoding=UTF-8",
        // Günlükleyici sağlayıcısı yok uyarısı çıktıyı kirletmesin
        "-Dslf4j.internal.verbosity=ERROR",
    )
}

tasks.jar {
    manifest { attributes("Implementation-Version" to providers.gradleProperty("tefsirdefteri.surum").get()) }
}

tasks.test {
    systemProperty("java.awt.headless", "true")
}

// org.jetbrains.compose.runtime'ın runtime-desktop ve runtime-saveable-desktop
// eserleri androidx eşleriyle aynı adı taşıyan boş yönlendirme jar'larıdır
// (yalnız META-INF). lib klasöründe ad çakışmasın diye dağıtıma alınmaz;
// asıl sınıflar androidx jar'larındadır.
distributions {
    main {
        contents {
            exclude { oge ->
                val yol = oge.file.invariantSeparatorsPath
                yol.contains("/org.jetbrains.compose.runtime/") &&
                    (oge.name.startsWith("runtime-desktop-") || oge.name.startsWith("runtime-saveable-desktop-"))
            }
        }
    }
}

// Windows başlatıcısı (tefsir-defteri.bat) her jar'ı CLASSPATH satırına tek tek yazar; uzun kurulum
// yolunda satır cmd.exe'nin 8191 karakter sınırını aşıp "The input line is too long" verir.
// Satır lib klasörünün jokerine çevrilir; uzunluk jar sayısından ve yoldan bağımsız kalır.
tasks.named<CreateStartScripts>("startScripts") {
    doLast {
        val bat = windowsScript
        val satirlar = bat.readLines().map { satir ->
            if (satir.startsWith("set CLASSPATH=")) "set CLASSPATH=%APP_HOME%\\lib\\*" else satir
        }
        check(satirlar.any { it == "set CLASSPATH=%APP_HOME%\\lib\\*" }) { "Windows başlatıcısında CLASSPATH satırı bulunamadı" }
        bat.writeText(satirlar.joinToString("\r\n", postfix = "\r\n"))
    }
}
