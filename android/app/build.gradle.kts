import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Signing: keystore.properties (Podhaven style) if present, otherwise the key kept in this private repo.
// It is the same key the old WebView app used, so this app installs over it and keeps her progress.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// GitHub Actions run number; the old WebView app used 1..15, so start well above it.
val build = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()

android {
    namespace = "io.github.splinteredapex.littlesparks"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.splinteredapex.littlesparks"
        minSdk = 23
        targetSdk = 35
        versionCode = 100 + build
        versionName = "2.0.$build"
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            } else {
                storeFile = file("littlesparks.jks")
                storePassword = "littlesparks-key"
                keyAlias = "littlesparks"
                keyPassword = "littlesparks-key"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.okhttp)
    implementation(libs.coroutines.android)
    implementation(libs.androidsvg)
}
