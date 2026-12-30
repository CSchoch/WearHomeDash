plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val appVersion = providers.gradleProperty("appVersion").get()

// major.minor.patch -> an integer that grows with every release, e.g. 1.2.3 -> 10203
val appVersionCode = appVersion.split(".").map(String::toInt).let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "minor and patch must be below 100: $appVersion" }
    major * 10_000 + minor * 100 + patch
}

// Release signing is configured through the environment so that no key ever lives in the
// repository. Without it, release builds are unsigned.
val keystoreFile = providers.environmentVariable("KEYSTORE_FILE").orNull

android {
    namespace = "com.example.myapplication"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.7"
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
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
    implementation(libs.androidx.ui)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.foundation.layout)
    implementation(libs.androidx.material)
    implementation(libs.androidx.runtime)
    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.lifecycle.runtime.compose) // collectAsStateWithLifecycle


    // Wear Compose (Material + Foundation + Navigation)
    implementation(libs.compose.material)
    implementation(libs.compose.foundation)
    implementation(libs.androidx.compose.navigation)

    // Compose Animation (AnimatedVisibility, expandVertically, etc.)
    implementation(libs.androidx.compose.animation)

    // Material Icons – full extended set for icon-name lookup
    implementation(libs.androidx.compose.material.icons.extended)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Compose Navigation
    implementation(libs.androidx.navigation.compose)

    // Paho MQTT Client für Android
    implementation(libs.org.eclipse.paho.client.mqttv3)
    implementation(libs.org.eclipse.paho.android.service)

    // LocalBroadcastManager aus AndroidX
    implementation(libs.androidx.localbroadcastmanager)

    // System text input (keyboard / dictation) for the settings screen
    implementation(libs.wear.input)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.json) // android.jar only contains stubs of org.json
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)
}
