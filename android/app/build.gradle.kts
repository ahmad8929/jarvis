plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.jarvis.app"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.jarvis.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            // Emulator → host loopback. For a physical device on the same LAN,
            // override in local.properties: BACKEND_BASE_URL=http://192.168.x.x:8080/
            val localUrl = project.findProperty("BACKEND_BASE_URL") as String?
                ?: "http://10.0.2.2:8080/"
            buildConfigField("String", "BACKEND_BASE_URL", "\"$localUrl\"")
        }
        release {
            // Set BACKEND_BASE_URL in local.properties or pass via -PBACKEND_BASE_URL=...
            // Falls back to Render URL placeholder — replace before distributing.
            val prodUrl = project.findProperty("BACKEND_BASE_URL") as String?
                ?: "https://jarvis-backend.onrender.com/"
            buildConfigField("String", "BACKEND_BASE_URL", "\"$prodUrl\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    implementation(libs.coroutines.android)

    // Room — local database for tasks, reminders, routines
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // DataStore — voice preferences
    implementation(libs.datastore.preferences)

    // EncryptedSharedPreferences — secure token storage
    implementation(libs.security.crypto)
}
