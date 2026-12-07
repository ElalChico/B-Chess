import java.util.Properties
import java.io.File

plugins {
    // KSP para Room (compilación ágil de procesamiento de símbolos)
    id("com.google.devtools.ksp") version "2.0.21-1.0.28"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21"

    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// El plugin de Google Services solo se aplica cuando google-services.json existe
// (no se sube al repo). Sin ese archivo el build sigue compilando; el modo
// Internet (WebRTC + Firebase) fallará en tiempo de ejecución con un mensaje
// claro en vez de romper el arranque.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val bchessVersion = providers.gradleProperty("bchessVersion").orElse("1.0.0").get()
// Minificación R8 del release: "false" por defecto (sin cambios de tamaño),
// "true" para un APK mucho más ligero (pendiente de validar en dispositivo).
val bchessMinify = providers.gradleProperty("bchessMinify").orElse("false").get().toBoolean()
val versionMatch = Regex("(\\d+)\\.(\\d+)\\.(\\d+)").matchEntire(bchessVersion)
    ?: throw GradleException("bchessVersion must use MAJOR.MINOR.PATCH, e.g. 1.0.1")
val versionMajor = versionMatch.groupValues[1].toLong()
val versionMinor = versionMatch.groupValues[2].toLong()
val versionPatch = versionMatch.groupValues[3].toLong()
require(versionMinor < 1_000 && versionPatch < 1_000) { "MINOR and PATCH must be below 1000" }
val bchessVersionCode = versionMajor * 1_000_000L + versionMinor * 1_000L + versionPatch
require(bchessVersionCode <= Int.MAX_VALUE) { "bchessVersion is too large for Android versionCode" }

// Firma de release: se usa keystore.properties si existe (no se sube al repo).
// Sin ese archivo, el release queda sin firmar y el proyecto sigue compilando.
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "com.bchess.android"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.bchess.android"
        minSdk = 26
        targetSdk = 34
        versionCode = bchessVersionCode.toInt()
        versionName = bchessVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            // APK UNIVERSAL: lleva las 4 ABIs, así que se puede instalar en
            // cualquier dispositivo Android (arm64, armv7, x86 y x86_64).
            // Es lo que se publica en cada release y lo que descarga la app.
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
        }
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 (minificación) es opcional y se activa con -PbchessMinify=true.
            // Aprieta mucho el APK (el DEX es la mayor parte del peso), pero
            // requiere validación en un dispositivo real antes de publicarlo.
            isMinifyEnabled = bchessMinify
            isShrinkResources = bchessMinify
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Basura de build / tooling que no se usa en runtime: la quitamos del APK.
            excludes += "/DebugProbesKt.bin"
            excludes += "META-INF/*.version"
        }
    }
}

tasks.register("verifyBchessReleaseSigning") {
    doLast {
        if (!keystorePropsFile.exists()) {
            throw GradleException("Create keystore.properties from keystore.properties.example before publishing a B-Chess release")
        }
        val requiredKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        val missing = requiredKeys.filter { keystoreProps.getProperty(it).isNullOrBlank() }
        if (missing.isNotEmpty()) {
            throw GradleException("Missing release signing values: ${missing.joinToString()}")
        }
    }
}

tasks.configureEach {
    // Sin product flavors, la tarea previa al release es "preReleaseBuild".
    if (name == "preReleaseBuild") dependsOn("verifyBchessReleaseSigning")
}

dependencies {
    // Core compartido (motor de transmisión/espectador para Android, web y escritorio).
    implementation(project(":shared-core"))

    // Core Android
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Compose BOM
    implementation(platform("androidx.compose:compose-bom:2024.10.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")

    // Serialization (for .bchess export/import)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.6.3")

    // OkHttp for downloading APK from GitHub releases
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okio:okio:3.9.0")

    // WebRTC (DataChannel P2P) — fork mantenido del original org.webrtc:google-webrtc
    implementation("io.getstream:stream-webrtc-android:1.3.10")

    // Firebase Realtime Database (solo señalización: SDP/ICE; una vez conectado, queda fuera de la partida)
    implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
    implementation("com.google.firebase:firebase-database-ktx")

    // CameraX para QR de emparejamiento (offline, sin Play Services)
    implementation("androidx.camera:camera-core:1.3.3")
    implementation("androidx.camera:camera-camera2:1.3.3")   // implementación interna requerida
    implementation("androidx.camera:camera-lifecycle:1.3.3")
    implementation("androidx.camera:camera-view:1.1.0")
    implementation("androidx.camera:camera-video:1.3.3")

    // ZXing core para decodificación QR (licencia Apache 2.0, sin dependencias extra)
    implementation("com.google.zxing:core:3.5.3")

    // Room (persistencia rating) + KSP (compilación Kotlin)
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Coroutines (ya vienen, pero explícito)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Local unit tests for the chess rules engine
    testImplementation("junit:junit:4.13.2")

    // JSON via Android built-in org.json - no extra dep needed, zero crash risk
    // Chess engine: custom pure-Kotlin engine compatible with Lichess/UCI/SAN/FEN
    // (chesslib compatible, without external dependency for max stability)

    debugImplementation("androidx.compose.ui:ui-tooling")
}
