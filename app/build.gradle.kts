plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.myapplication"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.7"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }
    }


    useLibrary("wear-sdk")

    buildFeatures {
        compose = true
    }
}

dependencies {
    // Core
    implementation(libs.play.services.wearable)
    implementation(libs.activity.compose)
    implementation(libs.core.splashscreen)

    // Compose BOM
    implementation(platform(libs.compose.bom))

    // UI
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    debugImplementation(libs.ui.tooling)
    debugImplementation(libs.ui.test.manifest)

    // Compose Material & Foundation (inkl. Pager + shadow)
    implementation("androidx.compose.ui:ui:1.10.6")
    implementation("androidx.compose.foundation:foundation:1.10.6")
    implementation("androidx.compose.foundation:foundation-layout:1.10.6")
    implementation("androidx.compose.material:material:1.6.7")
    implementation("androidx.compose.runtime:runtime:1.10.6")
    // Compose
    implementation(platform(libs.compose.bom))
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0") // collectAsStateWithLifecycle


    // Wear Compose (Material + Foundation + Navigation)
    implementation("androidx.wear.compose:compose-material:1.6.0")
    implementation("androidx.wear.compose:compose-foundation:1.6.0")
    implementation("androidx.wear.compose:compose-navigation:1.6.0")

    // Compose Animation (AnimatedVisibility, expandVertically, etc.)
    implementation("androidx.compose.animation:animation:1.10.6")

    // Material Icons – full extended set for icon-name lookup
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Compose Navigation
    implementation("androidx.navigation:navigation-compose:2.9.7")

    // Paho MQTT Client für Android
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
    implementation("org.eclipse.paho:org.eclipse.paho.android.service:1.1.1")

    // LocalBroadcastManager aus AndroidX
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")

    // Testing
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)
}
