plugins {
    // The Android application plugin in the root supplies the shared AGP version.
    id("com.android.library")
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.felipeserver.nous.designsystem"
    compileSdk = 37

    defaultConfig {
        minSdk = 29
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
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.material3)
}
