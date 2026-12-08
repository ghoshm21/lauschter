import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.ghoshm21.lauschter"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.ghoshm21.lauschter"
        // Old players (FiiO M7: Android 7, M11S: Android 10) and modern phones (Android 16) from one APK.
        minSdk = 21
        targetSdk = 36
        versionCode = 10
        versionName = "0.5.0"
    }

    // Release key: kept OUTSIDE the project (never committed). The file holds
    // storeFile, storePassword, keyAlias, keyPassword. Without it, release builds
    // fall back to the debug key so local builds keep working.
    val releaseKeyFile = File(System.getProperty("user.home"), "Android/keys/lauschter-signing.properties")
    signingConfigs {
        if (releaseKeyFile.exists()) {
            val key = Properties().apply { releaseKeyFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = File(key.getProperty("storeFile"))
                storePassword = key.getProperty("storePassword")
                keyAlias = key.getProperty("keyAlias")
                keyPassword = key.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
