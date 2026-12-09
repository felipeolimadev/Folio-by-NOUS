plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("ee.schimke.composeai.preview") version "0.19.17"
}

composePreview {
    variant.set("debug")
    sdkVersion.set(36)
}

val ciKeystorePath = providers.environmentVariable("ANDROID_CI_KEYSTORE_PATH").orNull
val ciKeystorePassword = providers.environmentVariable("ANDROID_CI_KEYSTORE_PASSWORD").orNull
val ciKeyAlias = providers.environmentVariable("ANDROID_CI_KEY_ALIAS").orNull
val ciKeyPassword = providers.environmentVariable("ANDROID_CI_KEY_PASSWORD").orNull
val googleWebClientId = providers.gradleProperty("NOUS_GOOGLE_WEB_CLIENT_ID")
    .orElse(providers.environmentVariable("NOUS_GOOGLE_WEB_CLIENT_ID"))
    .getOrElse("")
val ciSigningEnabled = listOf(ciKeystorePath, ciKeystorePassword, ciKeyAlias, ciKeyPassword)
    .all { !it.isNullOrBlank() }

android {
    namespace = "com.felipeserver.nous_readitlater"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.felipeserver.nous_readitlater"
        minSdk = 31
        targetSdk = 36
        versionCode = 9
        versionName = "1.0.17"
        buildConfigField("String", "NOUS_GOOGLE_WEB_CLIENT_ID", "\"${googleWebClientId.replace("\\", "\\\\").replace("\"", "\\\"")}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (ciSigningEnabled) {
            create("ciDebug") {
                storeFile = file(ciKeystorePath!!)
                storePassword = ciKeystorePassword!!
                keyAlias = ciKeyAlias!!
                keyPassword = ciKeyPassword!!
            }
        }
    }

    buildTypes {
        getByName("debug") {
            if (ciSigningEnabled) {
                signingConfig = signingConfigs.getByName("ciDebug")
            }
        }
        release {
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
        buildConfig = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

val nousPin = groovy.json.JsonSlurper().parse(rootProject.file("gradle/nous-design-system.lock.json")) as Map<*, *>
val nousVersion = nousPin["version"] as String

dependencies {
    implementation("com.felipeserver.nous:designsystem:$nousVersion")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.klead)
    implementation(libs.readability4k)
    implementation(libs.xberg.html.to.markdown)
    implementation(libs.enriched.markdown.compose)
    implementation(libs.multiplatform.markdown.android)
    implementation(libs.multiplatform.markdown.m3)
    implementation(libs.multiplatform.markdown.coil3)
    implementation(libs.coil.network.okhttp)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.coil.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.play.services.auth)
    implementation(libs.work.runtime.ktx)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
