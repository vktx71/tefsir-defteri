import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

// Uygulamanın görünen sürümü; paket sürümleri aşağıda ayrıca verilir
val uygulamaSurumu = providers.gradleProperty("tefsirdefteri.surum").get()

kotlin {
    jvmToolchain(21)
    jvm()

    sourceSets {
        val jvmMain by getting {
            kotlin.srcDir("src/main/kotlin")
            resources.srcDir("src/main/resources")
            dependencies {
                implementation(project(":shared"))
                // Kurulu paket komut satırı alt komutlarını da çalıştırır (Ana.kt, CliGirisi)
                implementation(project(":cli"))
                implementation(compose.desktop.currentOs)
                implementation(libs.compose.components.resources)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.jna)
            }
        }
        val jvmTest by getting {
            kotlin.srcDir("src/test/kotlin")
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

// Sürüm, çalışma anında okunabilsin diye kaynak olarak üretilir
val surumKaynagi = layout.buildDirectory.dir("uretilen/surum")
val surumDosyasi by tasks.registering {
    val cikti = surumKaynagi
    val surum = uygulamaSurumu
    inputs.property("surum", surum)
    outputs.dir(cikti)
    doLast {
        val f = cikti.get().file("tefsir-defteri-surum.txt").asFile
        f.parentFile.mkdirs()
        f.writeText(surum)
    }
}
kotlin.sourceSets.getByName("jvmMain").resources.srcDir(surumDosyasi)

compose.desktop {
    application {
        mainClass = "com.vktx71.tefsirdefteri.masaustu.AnaKt"
        jvmArgs += listOf("-Dfile.encoding=UTF-8", "-Xmx1g", "-Dslf4j.internal.verbosity=ERROR")

        buildTypes.release.proguard {
            // Yansımayla yüklenen PDF ve ICU sınıfları küçültmede kırılmasın
            isEnabled.set(false)
        }

        nativeDistributions {
            // Windows: MSI ve EXE kurucu; Linux: deb, rpm ve AppImage
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.AppImage)
            packageName = "tefsir-defteri"
            packageVersion = uygulamaSurumu
            // WiX (MSI/EXE) Windows-1252 kod sayfası kullanır; Türkçe "ı/ş" LGHT0311 hatası verir. Üst veri yalnız ASCII olmalı.
            description = "Tefsir Defteri - Quran Tafsir Reader and E-Book Builder"
            vendor = "vktx71"
            copyright = "GPL-3.0-only"
            licenseFile.set(rootProject.file("../LICENSE"))
            // Kurulum klasörüne konsol başlatıcıları (tefsir-defteri-cli, tefsir-defteri-cli.bat) girer;
            // paketle gelen Java'yla CLI'ı çalıştırırlar (Windows'ta pencere başlatıcısı konsola yazamaz)
            appResourcesRootDir.set(project.layout.projectDirectory.dir("paket-kaynaklari"))
            // jlink için gereken modüller (Swing, masaüstü bütünleşmesi, HTTP, XML).
            // jdk.localedata: Türkçe ve Arapça tarih/sayı biçimleri; yoksa tarih "2026 Dec 3" diye kök yerele düşer.
            modules("java.desktop", "java.naming", "java.net.http", "java.sql", "java.xml", "jdk.crypto.ec", "jdk.unsupported", "jdk.localedata")
            // .tdp dosyaları kurulumla uygulamaya bağlanır; dosya yöneticisinde çift tıklama defteri açar
            fileAssociation(
                mimeType = "application/x-tefsir-defteri",
                extension = "tdp",
                description = "Tefsir Defteri",
                linuxIconFile = project.file("simgeler/tefsir-defteri.png"),
                windowsIconFile = project.file("simgeler/tefsir-defteri.ico"),
            )

            linux {
                packageName = "tefsir-defteri"
                debPackageVersion = uygulamaSurumu
                rpmPackageVersion = uygulamaSurumu.replace('-', '.')
                appCategory = "Office"
                menuGroup = "Office;Education;"
                shortcut = true
                iconFile.set(project.file("simgeler/tefsir-defteri.png"))
            }
            windows {
                // MSI sürümünün ana numarası sıfır olamaz; Windows paketleri 1.x ile başlar
                msiPackageVersion = "1." + uygulamaSurumu.substringAfter('.')
                exePackageVersion = "1." + uygulamaSurumu.substringAfter('.')
                menuGroup = "Tefsir Defteri"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Sabit yükseltme kodu: yeni sürüm eskisinin üzerine kurulur
                upgradeUuid = "6f1d6d2e-4a5b-4f0e-9a51-6b8d7c3e2a10"
                iconFile.set(project.file("simgeler/tefsir-defteri.ico"))
            }
        }
    }
}

// Linux CLI başlatıcısı paket kaynaklarına kopyalanırken çalıştırılabilir kalsın
tasks.matching { it.name == "prepareAppResources" }.withType<Sync>().configureEach {
    filesMatching("tefsir-defteri-cli") { permissions { unix("rwxr-xr-x") } }
}
// jpackage uygulama görüntüsüne kopyalarken çalıştırma iznini düşürür; kurucular (deb, rpm,
// AppImage) bu görüntüden üretildiği için izin görüntüde geri verilir
tasks.matching { it.name == "createDistributable" || it.name == "createReleaseDistributable" }.configureEach {
    doLast {
        outputs.files.asFileTree.matching { include("**/resources/tefsir-defteri-cli") }.forEach { it.setExecutable(true, false) }
    }
}

// Paketteki konsol başlatıcıları (tefsir-defteri-cli, tefsir-defteri-cli.bat) runtime/bin/java(.exe)
// ile çalışır; Compose jlink'i varsayılan olarak --strip-native-commands ile çağırıp bu dosyayı siler.
// Ayar Compose'ta yalnız iç (internal) özellik olduğundan yansımayla kapatılır.
// Compose bu değeri kendi afterEvaluate adımında yazdığından ayar ondan sonra yapılır.
afterEvaluate {
    tasks.withType<org.jetbrains.compose.desktop.application.tasks.AbstractJLinkTask>().configureEach {
        @Suppress("UNCHECKED_CAST")
        val ozellik = javaClass.methods.firstOrNull { it.name.startsWith("getStripNativeCommands") }?.invoke(this) as? Property<Boolean>
        ozellik?.set(false) ?: logger.warn("jlink: stripNativeCommands ayarı bulunamadı; paketteki CLI sistem Java'sına düşer")
    }
}

// Türkçe Windows'ta jpackage, WiX kimliklerini (ICON_, cprogId) yerel dile göre küçültür ("ıcon_")
// ve candle CNDL0014 ile durur. jpackage JVM'i İngilizce yerelle çalışsın diye görev süresince
// JAVA_TOOL_OPTIONS'a user.language=en ve user.country=US eklenir (Gradle çocuk sürecin ortamını
// System.getenv()'den kurar). Compose bağımsız değişkenleri @dosya ile verdiğinden -J bayrağı kullanılamaz.
if (System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) {
    tasks.withType<org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask>().configureEach {
        // Görev bitince (başarısız olsa da sonraki görevde) eski değer geri yazılır
        val ad = "JAVA_TOOL_OPTIONS"
        val ingilizce = "-Duser.language=en -Duser.country=US"
        fun ortamiYaz(deger: String?) {
            val ortam = System.getenv()
            val alan = ortam.javaClass.getDeclaredField("m").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val m = alan.get(ortam) as MutableMap<String, String>
            if (deger == null) m.remove(ad) else m[ad] = deger
        }
        doFirst {
            val eski = System.getenv(ad)
            if (eski != null && ingilizce in eski) ortamiYaz(eski.replace(ingilizce, "").trim().ifEmpty { null })
            val su = System.getenv(ad).orEmpty()
            if ("user.language" !in su) {
                runCatching { ortamiYaz("$su $ingilizce".trim()) }.onFailure {
                    logger.warn(
                        "jpackage İngilizce yerele alınamadı ($it). Türkçe Windows'ta MSI/EXE için önce " +
                            "'set JAVA_TOOL_OPTIONS=$ingilizce' çalıştırın.",
                    )
                }
            }
        }
        doLast {
            val su = System.getenv(ad) ?: return@doLast
            if (ingilizce in su) runCatching { ortamiYaz(su.replace(ingilizce, "").trim().ifEmpty { null }) }
        }
    }
}
