import java.util.Properties

// Dev B: bật kết nối Firebase Emulator bằng `./gradlew installDebug -PuseFirebaseEmulator=true`.
// Mặc định = false → app vẫn chạy FakeRepository (Dev A không bị ảnh hưởng).
val useFirebaseEmulator = providers.gradleProperty("useFirebaseEmulator").orNull == "true"
// Demo trên máy thật: `-PuseFirebaseProd=true` → Firebase impl trỏ PRODUCTION find-353a4
// (không qua Emulator). Mặc định false → Fake repo như cũ.
val useFirebaseProd = providers.gradleProperty("useFirebaseProd").orNull == "true"
// Host emulator: mặc định 10.0.2.2 (Android emulator). Máy thật qua USB:
// `-PuseFirebaseEmulator=true -PfirebaseEmulatorHost=127.0.0.1` + `adb reverse tcp:<port> tcp:<port>`.
val firebaseEmulatorHost = providers.gradleProperty("firebaseEmulatorHost").orElse("10.0.2.2").get()

// Release signing: đọc keystore.properties (đã gitignore — không hardcode mật khẩu).
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
    Properties().apply {
        if (keystorePropertiesFile.exists()) {
            keystorePropertiesFile.inputStream().use { load(it) }
        }
    }

// Google Maps API key: đọc từ local.properties (gitignored) — Sprint 6 Dev A.
val localPropertiesFile = rootProject.file("local.properties")
val localProperties =
    Properties().apply {
        if (localPropertiesFile.exists()) {
            localPropertiesFile.inputStream().use { load(it) }
        }
    }

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.dagger.hilt.android")
    id("com.google.devtools.ksp")
    id("org.jlleitschuh.gradle.ktlint")
    id("io.gitlab.arturbosch.detekt")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    namespace = "com.haitech.find"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.haitech.find"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0-rc1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "USE_FIREBASE_EMULATOR", useFirebaseEmulator.toString())
        buildConfigField("boolean", "USE_FIREBASE_PROD", useFirebaseProd.toString())
        buildConfigField("String", "FIREBASE_EMULATOR_HOST", "\"$firebaseEmulatorHost\"")
        // ${MAPS_API_KEY} trong AndroidManifest — điền key thật vào local.properties
        manifestPlaceholders["MAPS_API_KEY"] = localProperties.getProperty("MAPS_API_KEY", "")
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                // storeFile có thể nằm ở rootProject (fin.d-release.keystore) hoặc app/
                val storeFilePath = keystoreProperties.getProperty("storeFile")
                storeFile =
                    rootProject.file(storeFilePath).takeIf { it.exists() }
                        ?: file(storeFilePath)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig =
                if (keystorePropertiesFile.exists()) {
                    signingConfigs.getByName("release")
                } else {
                    null // chưa có keystore → assembleRelease sẽ unsigned (cần tạo keystore.properties)
                }
            buildConfigField("boolean", "USE_FIREBASE_EMULATOR", "false")
            buildConfigField("boolean", "USE_FIREBASE_PROD", "false")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // maps-compose/play-services kéo androidx.core:1.15.0 (cần compileSdk 35) —
    // ép về 1.13.1 tương thích compileSdk 34, API dùng đều có từ bản cũ.
    configurations.all {
        resolutionStrategy {
            force("androidx.core:core:1.13.1", "androidx.core:core-ktx:1.13.1")
        }
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Không nén file model TFLite để MappedByteBuffer load trực tiếp từ assets
    androidResources {
        noCompress += listOf("tflite")
    }
}

dependencies {
    // AndroidX & Lifecycle
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.activity:activity-compose:1.9.2")

    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-text-google-fonts")

    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.8.0")

    // Hilt Dependency Injection
    implementation("com.google.dagger:hilt-android:2.52")
    ksp("com.google.dagger:hilt-compiler:2.52")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Firebase (BOM quản lý version đồng bộ)
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-functions")

    // Sprint 7 Dev B: App Check (chống bot spam Cloud Functions) + Crashlytics
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    // appcheck-debug để implementation (không phải debugImplementation): FinDApplication
    // tham chiếu DebugAppCheckProviderFactory trong main source set — release compile
    // cần thấy class dù runtime vẫn chọn PlayIntegrity theo BuildConfig.DEBUG.
    implementation("com.google.firebase:firebase-appcheck-debug")
    implementation("com.google.firebase:firebase-crashlytics")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // BiometricPrompt (Sprint 2 Dev B)
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")

    // CameraX (Sprint 5 Dev A — eKYC quét khuôn mặt)
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("androidx.concurrent:concurrent-futures:1.2.0")
    // Firebase kéo listenablefuture bản "empty-to-avoid-conflict" → cần Guava đầy đủ cho CameraX
    implementation("com.google.guava:guava:33.4.8-android")

    // ML Kit Face Detection + TensorFlow Lite (Sprint 5 Dev B — eKYC liveness/embedding)
    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("org.tensorflow:tensorflow-lite:2.14.0")

    // Google Maps + Vị trí (Sprint 6 Dev A — bản đồ chi nhánh)
    implementation("com.google.maps.android:maps-compose:6.4.1")
    implementation("com.google.android.gms:play-services-maps:19.0.0")
    implementation("com.google.android.gms:play-services-location:21.1.0")

    // Unit Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("com.google.truth:truth:1.4.4")
    testImplementation("io.mockk:mockk:1.13.12")
    testImplementation("androidx.arch.core:core-testing:2.2.0")

    // Android Testing
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

ktlint {
    android.set(true)
    // Sprint 1 DoD: bắt buộc ktlintCheck pass 100% trước khi mở PR vào develop
    ignoreFailures.set(false)
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.PLAIN)
    }
}

detekt {
    toolVersion = "1.23.6"
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    // Sprint 1 DoD: bắt buộc detekt pass 100% trước khi mở PR vào develop
    ignoreFailures = false
}
