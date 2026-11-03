import java.io.FileInputStream
import java.util.Properties
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
}

// Kunci tanda tangan rilis disimpan di luar repo. local.properties berisi
// RELEASE_SIGNING_PROPERTIES=<path ke signing.properties> (storeFile, storePassword, keyAlias, keyPassword).
val releaseSigning: Properties? = run {
    val local = Properties()
    rootProject.file("local.properties").takeIf { it.exists() }?.let { f -> FileInputStream(f).use(local::load) }
    val path = local.getProperty("RELEASE_SIGNING_PROPERTIES")
        ?: providers.gradleProperty("RELEASE_SIGNING_PROPERTIES").orNull
    path?.let(::file)?.takeIf { it.exists() }?.let { f -> Properties().apply { FileInputStream(f).use(::load) } }
}

// API key Google Maps SDK for Android, tidak ditulis di repo. Isi MAPS_API_KEY di local.properties
// (atau -PMAPS_API_KEY=...). Tanpa key, build debug tetap jalan tetapi peta dashboard kosong.
val mapsApiKey: String = run {
    val local = Properties()
    rootProject.file("local.properties").takeIf { it.exists() }?.let { f -> FileInputStream(f).use(local::load) }
    (local.getProperty("MAPS_API_KEY") ?: providers.gradleProperty("MAPS_API_KEY").orNull).orEmpty().trim()
}

// Local builds can run without a Firebase project configuration.
// Crashlytics butuh google-services.json yang sama, jadi ikut diterapkan bersama.
if (file("google-services.json").exists() &&
    providers.gradleProperty("ENABLE_FIREBASE").orElse("true").get().toBoolean()
) {
    pluginManager.apply("com.google.gms.google-services")
    pluginManager.apply("com.google.firebase.crashlytics")
}

android {
    namespace = "id.sch.smanegeri1babatlmg.presensi"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "id.sch.smanegeri1babatlmg.presensi"
        minSdk = 26
        targetSdk = 37
        // Naikkan versionCode setiap APK baru dibagikan; server bisa menolak versi lama (ANDROID_MIN_VERSION_CODE).
        versionCode = 6
        versionName = "1.2.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Crashlytics hanya mengumpulkan crash dari build rilis (lihat AndroidManifest.xml).
        manifestPlaceholders["crashlyticsEnabled"] = "false"
        manifestPlaceholders["mapsApiKey"] = mapsApiKey
    }

    signingConfigs {
        if (releaseSigning != null) create("release") {
            storeFile = file(releaseSigning.getProperty("storeFile"))
            storePassword = releaseSigning.getProperty("storePassword")
            keyAlias = releaseSigning.getProperty("keyAlias")
            keyPassword = releaseSigning.getProperty("keyPassword")
        }
    }

    flavorDimensions += "environment"
    productFlavors {
        create("dev") {
            dimension = "environment"
            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"http://10.0.2.2:8000/api/v1/\""
            )
        }
        create("deviceDev") {
            dimension = "environment"
            val localProperties = Properties()
            val localPropertiesFile = rootProject.file("local.properties")
            if (localPropertiesFile.exists()) {
                FileInputStream(localPropertiesFile).use(localProperties::load)
            }
            val apiBaseUrl = localProperties.getProperty(
                "API_DEVICE_BASE_URL",
                "http://192.168.1.100:8000/api/v1/"
            ).trim().trimEnd('/')
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl/\"")
        }
        create("staging") {
            dimension = "environment"
            val localProperties = Properties()
            val localPropertiesFile = rootProject.file("local.properties")
            if (localPropertiesFile.exists()) {
                FileInputStream(localPropertiesFile).use(localProperties::load)
            }
            val apiBaseUrl = localProperties.getProperty("STAGING_API_BASE_URL")
                ?: providers.gradleProperty("STAGING_API_BASE_URL")
                .orElse("https://staging.example.invalid/api/v1/")
                .get()
            buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrl.trim().trimEnd('/')}/\"")
        }
        create("production") {
            dimension = "environment"
            val apiBaseUrl = providers.gradleProperty("PRODUCTION_API_BASE_URL")
                .orElse("https://production.example.invalid/api/v1/")
                .get()
                .trimEnd('/')
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl/\"")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            manifestPlaceholders["crashlyticsEnabled"] = "true"
            // R8: pangkas kode & resource. Aturan tambahan di src/main/keepRules/.
            optimization {
                enable = true
            }
            // HP peserta semuanya ARM; library x86/x86_64 (±28 MB) hanya dipakai emulator.
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        // Model TFLite wajah di-memory-map dari assets, jadi tidak boleh dikompresi di APK.
        noCompress += "tflite"
    }
}

dependencies {
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.coil.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.work.runtime)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.crashlytics)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    
    implementation(libs.kotlinx.serialization.json)
    
    implementation(libs.navigation.compose)
    implementation(libs.datastore.preferences)
    
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)

    // Google Maps Compose
    implementation("com.google.maps.android:maps-compose:4.4.1")
    implementation("com.google.android.gms:play-services-maps:18.2.0")

    // CameraX untuk antarmuka kamera
    val camerax_version = "1.3.3"
    implementation("androidx.camera:camera-core:${camerax_version}")
    implementation("androidx.camera:camera-camera2:${camerax_version}")
    implementation("androidx.camera:camera-lifecycle:${camerax_version}")
    implementation("androidx.camera:camera-view:${camerax_version}")

    // Google ML Kit untuk mendeteksi wajah dengan cepat
    implementation("com.google.mlkit:face-detection:16.1.6")

    // TensorFlow Lite untuk ekstraksi descriptor wajah 128 dimensi (model face-api.js, sama dengan web)
    implementation("org.tensorflow:tensorflow-lite:2.16.1")

    implementation("androidx.compose.material:material-icons-extended")
}

val verifyFaceAssets by tasks.registering {
    val expected = mapOf(
        "src/main/assets/face/face_landmark_68.tflite" to "7661b4fd200a26204bc002b66ae592a9f6183bd1a0c593fefe99c0a845f9d7fe",
        "src/main/assets/face/face_recognition.tflite" to "af9b49c0a4d31e71a605b3d749bd420170dee85f43b49731e6444cf04c66b512",
        "src/androidTest/assets/face-parity/fixtures.json" to "74a0ddaa4c32a106e359cb148bfb3e7a4ae3d57719e9a719b65051773d7cf879"
    ).mapKeys { file(it.key) }
    inputs.files(expected.keys)
    doLast {
        expected.forEach { (asset, checksum) ->
            val digest = MessageDigest.getInstance("SHA-256")
            asset.inputStream().use { stream ->
                val buffer = ByteArray(8192)
                while (true) { val n = stream.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            check(actual == checksum) { "Face parity asset checksum mismatch: ${asset.name}" }
        }
    }
}
tasks.named("preBuild") { dependsOn(verifyFaceAssets) }

// APK rilis tanpa kunci rilis tidak bisa dipasang menimpa versi peserta; gagalkan build lebih awal.
tasks.matching { it.name.startsWith("assemble") && it.name.endsWith("Release") || it.name.startsWith("bundle") && it.name.endsWith("Release") }
    .configureEach {
        // Salin ke variabel lokal: configuration cache tidak bisa menyimpan referensi ke objek skrip.
        val hasReleaseSigning = releaseSigning != null
        val hasMapsApiKey = mapsApiKey.isNotEmpty()
        doFirst {
            check(hasReleaseSigning) {
                "Kunci rilis tidak ditemukan. Isi RELEASE_SIGNING_PROPERTIES di local.properties (lihat local.properties.example)."
            }
            // Tanpa key, peta di dashboard peserta kosong tanpa pesan error.
            check(hasMapsApiKey) {
                "MAPS_API_KEY tidak ditemukan. Isi di local.properties atau -PMAPS_API_KEY=... (lihat local.properties.example)."
            }
        }
    }
