plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release builds pass the tag's semver as -Ppadla.version=1.2.3.
val appVersion = providers.gradleProperty("padla.version").getOrElse("0.0.0")
val (major, minor, patch) = appVersion.substringBefore('-').split('.').map(String::toInt)

android {
    namespace = "io.github.lechaosx.padla"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.lechaosx.padla"
        minSdk = 34
        targetSdk = 37
        versionCode = (major * 1_000_000 + minor * 1_000 + patch).coerceAtLeast(1)
        versionName = appVersion
    }

    signingConfigs {
        create("release") {
            providers.environmentVariable("PADLA_KEYSTORE").orNull?.let { storeFile = file(it) }
            storePassword = providers.environmentVariable("PADLA_KEYSTORE_PASSWORD").orNull
            keyAlias = providers.environmentVariable("PADLA_KEY_ALIAS").orNull
            keyPassword = providers.environmentVariable("PADLA_KEY_PASSWORD").orNull
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
    }

    buildFeatures {
        compose = true
    }

    lint {
        warningsAsErrors = true
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
