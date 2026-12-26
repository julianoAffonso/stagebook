import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.roborazzi)
}

// Automatic version from git. versionCode is the commit count: it only grows, so each new APK installs over the previous
// one, and it is what the update check compares. versionName is 0.<MINOR>.<commits since that minor began> (commit);
// "+" = build with uncommitted changes. 0.2 begins with the side menu and PDF songs (user, 16/11): MINOR_BASE is the
// commit count of main once that pull request is merged, so that release is 0.2.0 and the next ones 0.2.x.
fun git(vararg args: String) = providers.exec { commandLine("git", *args) }.standardOutput.asText.get().trim()
val commits = git("rev-list", "--count", "HEAD").toInt()
val commit = git("rev-parse", "--short", "HEAD") + if (git("status", "--porcelain").isNotEmpty()) "+" else ""
val MINOR = 2
val MINOR_BASE = 1336
val patch = (commits - MINOR_BASE).coerceAtLeast(0)

// Signing key for published versions: it stays OUTSIDE the repository (the code is public). Without it, the release
// isn't signed and can't be published. Losing the key = devices no longer accept updates.
// The address the app's own errors go to (data/ErrorReports, tools/error-relay). It is no secret, but it is given only to
// the maker's builds: one without it (a fork, a clone) sends nothing.
val errorsFile = file(System.getProperty("user.home") + "/.android/stagebook-errors.properties")
val errorRelay: String = (if (errorsFile.exists()) Properties().apply { errorsFile.inputStream().use { load(it) } }.getProperty("relay") else null)
    ?: System.getenv("STAGEBOOK_ERROR_RELAY") ?: ""

val releaseKey = Properties()
val releaseKeyFile = file(System.getProperty("user.home") + "/.android/stagebook-release.properties")
if (releaseKeyFile.exists()) releaseKeyFile.inputStream().use { releaseKey.load(it) }

android {
    namespace = "br.app.stagebook"
    compileSdk = 37

    defaultConfig {
        applicationId = "br.app.stagebook"
        minSdk = 28          // Android 9: Fire HD 10 (2019) and simpler tablets
        targetSdk = 37
        versionCode = commits
        versionName = "0.$MINOR.$patch ($commit)"
        manifestPlaceholders["errorRelay"] = errorRelay
    }

    signingConfigs {
        if (releaseKey.isNotEmpty()) create("release") {
            storeFile = file(releaseKey.getProperty("storeFile"))
            storePassword = releaseKey.getProperty("storePassword")
            keyAlias = releaseKey.getProperty("keyAlias")
            keyPassword = releaseKey.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    // screenshots of the screens (Robolectric + Roborazzi): ./gradlew recordRoborazziDebug
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // captures folder (T39): -PshotsLang=en and -PshotsDir=<folder> reach the screenshot tests
        unitTests.all { test ->
            // Robolectric with Compose dialogs and sheets outgrew the 512 MB default and died with OutOfMemoryError
            test.maxHeapSize = "2g"
            // the classes go to several processes at once: half the cores, three at most (2 GB each)
            test.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 3)
            test.systemProperty("shots.lang", project.findProperty("shotsLang")?.toString().orEmpty())
            test.systemProperty("shots.dir", project.findProperty("shotsDir")?.toString().orEmpty())
            // a failed test says why in the CI log (it printed only the exception's class, and a test that fails only there had no clue)
            test.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; events("failed") }
        }
    }

    // audio engine (player): comes ready from build_native.sh, the same command as the validated engine
    sourceSets.getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("native").get().asFile)
    // same effect as the validated version's android:extractNativeLibs="true"
    packaging {
        jniLibs { useLegacyPackaging = true }
    }
    // PdfBox's fonts and Asian cmaps only draw text; the app only recompresses a PDF's images (user, 22/11). The app's own
    // assets have no folder with these names (assets/web only)
    androidResources { ignoreAssetsPatterns += listOf("<dir>cmap", "<dir>ttf") }
}

// arm64 = TCL and phones; armeabi-v7a = Fire HD 10 (32-bit Fire OS); x86_64 = emulator
val buildNative = tasks.register<Exec>("buildNative") {
    val native = layout.buildDirectory.dir("native").get().asFile
    inputs.files("src/main/cpp/engine.c", "src/main/cpp/third_party/stb_vorbis.c", "src/main/cpp/third_party/dr_mp3.h", "src/main/cpp/third_party/dr_wav.h", "build_native.sh")
    outputs.dir(native)
    commandLine("./build_native.sh", native.absolutePath)
}
tasks.named("preBuild") { dependsOn(buildNative) }

tasks.withType<Test>().configureEach {
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
}

// Test names are sentences in backticks, and Kotlin/JVM refuses . ; : / [ ] < > \ in them ("Name contains illegal
// characters"), only after a full compile. This check runs first and says where to change (the project's separator is "
// - ").
val checkTestNames = tasks.register("checkTestNames") {
    val sources = fileTree("src/test") { include("**/*.kt") }
    inputs.files(sources)
    doLast {
        val name = Regex("""fun\s+`([^`]*)`""")
        val bad = sources.files.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                name.find(line)?.groupValues?.get(1)?.takeIf { n -> n.any { it in ".;:/[]<>\\" } }
                    ?.let { "${f.relativeTo(projectDir)}:${i + 1}: `$it`" }
            }
        }
        if (bad.isNotEmpty()) {
            throw GradleException("Nome de teste com caractere que o Kotlin recusa (. ; : / [ ] < > \\), troque por \" - \":\n" + bad.joinToString("\n"))
        }
    }
}
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("UnitTestKotlin") }.configureEach { dependsOn(checkTestNames) }

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    // PDF compression on attach (user, 22/11): Apache 2.0. Without its cryptography (password PDFs are refused anyway)
    implementation(libs.pdfbox.android) { exclude(group = "org.bouncycastle") }
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.reorderable)
    implementation(libs.zxing.core)
    // setlist QR scanner: CameraX + ZXing, no Google service
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
