import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.agcp)
    alias(libs.plugins.kotlin.compose)
}

configurations.all {
    resolutionStrategy {
        force("com.huawei.android.hms:security-base:2.0.0.302")
        force("com.huawei.android.hms:security-encrypt:2.0.0.302")
    }
}

/**
 * Release signing material. Locally it is read from `keystore.properties` (never committed);
 * CI supplies the same values through RELEASE_* environment variables.
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        FileInputStream(file).use { load(it) }
    }
}

fun signingValue(property: String, environment: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(environment)

val releaseStorePath = signingValue("storeFile", "RELEASE_KEYSTORE_PATH")
val releaseStorePassword = signingValue("storePassword", "RELEASE_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "RELEASE_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "RELEASE_KEY_PASSWORD")

android {
    namespace = "com.nothingmusic"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.nothingmusic"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
        }
    }

    signingConfigs {
        create("release") {
            if (releaseStorePath != null && releaseStorePassword != null &&
                releaseKeyAlias != null && releaseKeyPassword != null
            ) {
                val store = rootProject.file(releaseStorePath)
                if (store.exists()) {
                    storeFile = store
                    storePassword = releaseStorePassword
                    keyAlias = releaseKeyAlias
                    keyPassword = releaseKeyPassword
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Fragment 1.0.0 arrives transitively through androidx.media; the Activity Result APIs
    // require 1.3.0 or newer (lint: InvalidFragmentVersionForActivityResult).
    implementation("androidx.fragment:fragment:1.8.9")

    // HMS
    implementation("com.huawei.hms:base:6.11.0.302")
    implementation("com.huawei.hms:hwid:6.14.0.300")
    implementation("com.huawei.hms:push:6.13.0.302")
    implementation("com.huawei.hms:hianalytics:6.12.0.301")
    implementation("com.huawei.hms:iap:6.16.6.306")

    // libVLC
    implementation("org.videolan.android:libvlc-all:3.6.0")

    // MediaSession
    implementation("androidx.media:media:1.0.0")
}
