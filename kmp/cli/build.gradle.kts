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
