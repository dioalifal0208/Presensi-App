import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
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
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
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
            optimization {
                enable = false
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
}

dependencies {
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
    implementation(libs.security.crypto)
    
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

    // TensorFlow Lite untuk ekstraksi 128-dimensional face descriptor
    implementation("org.tensorflow:tensorflow-lite:2.16.1")

    implementation("androidx.compose.material:material-icons-extended")
}