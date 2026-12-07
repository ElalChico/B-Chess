plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.bchess.shared"
    compileSdk = 34
    defaultConfig {
        minSdk = 26
        targetSdk = 34
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
kotlin {
    androidTarget()
    wasmJs {
        binaries.executable()
        browser {
            testTask {
                useKarma {
                    useChromeHeadless()
                    webpackConfig.cssSupport { enabled = true }
                }
            }
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                // Use explicit versions matching Compose Multiplatform 1.6.8 (Kotlin 2.0.21)
                // These artifacts have multiplatform variants (JVM, Android, Wasm)
                val composeVersion = "1.6.8"
                implementation("androidx.compose.runtime:runtime:$composeVersion")
                implementation("androidx.compose.foundation:foundation:$composeVersion")
                implementation("androidx.compose.material3:material3:$composeVersion")
                implementation("androidx.compose.animation:animation:$composeVersion")
                implementation("androidx.compose.ui:ui:$composeVersion")
                implementation("androidx.compose.ui:ui-graphics:$composeVersion")
                implementation("androidx.compose.ui:ui-text:$composeVersion")
                implementation("androidx.compose.ui:ui-unit:$composeVersion")
                implementation("androidx.compose.ui:ui-util:$composeVersion")
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
            }
        }
        val androidMain by getting {
            dependencies {
                implementation("androidx.core:core-ktx:1.13.1")
                implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
                implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
                implementation("androidx.room:room-ktx:2.6.1")
                implementation("com.squareup.okhttp3:okhttp:4.12.0")
                implementation("io.getstream:stream-webrtc-android:1.3.10")
                implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
                implementation("com.google.firebase:firebase-database-ktx")
                implementation("androidx.camera:camera-core:1.3.3")
                implementation("androidx.camera:camera-camera2:1.3.3")
                implementation("androidx.camera:camera-lifecycle:1.3.3")
                implementation("androidx.camera:camera-view:1.1.0")
                implementation("com.google.zxing:core:3.5.3")
            }
        }
        val wasmJsMain by getting {
            dependencies {
                // Common Compose artifacts already have Wasm variants from commonMain
                // Only add Wasm-specific dependencies here
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
                implementation("org.khronos.webgl:webgl:1.0.0-pre.12")
            }
        }
    }
}

// Compose compiler options
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    kotlinOptions {
        freeCompilerArgs += listOf(
            "-P",
            "plugin:androidx.compose.compiler.plugins.kotlin:suppressKotlinVersionCompatibilityCheck=true"
        )
    }
}