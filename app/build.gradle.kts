plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Release builds pass the tag's semver as -Ppadla.version=1.2.3.
val appVersion = providers.gradleProperty("padla.version").getOrElse("0.0.0")
// Three digits each for minor and patch keep versionCode increasing with the version.
val (major, minor, patch) = Regex("""(\d+)\.(\d{1,3})\.(\d{1,3})(-[0-9A-Za-z.-]+)?""").matchEntire(appVersion)
    ?.groupValues?.subList(1, 4)?.map(String::toInt)
    ?: throw GradleException("padla.version must be MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH-prerelease with MINOR and PATCH below 1000, got '$appVersion'")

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
            // The keystore file is the secret; the signing tooling requires a password, so it is public.
            storePassword = "android"
            keyAlias = "padla"
            keyPassword = "android"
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        warningsAsErrors = true
        // These fire whenever a newer version is published, so they would fail unchanged commits.
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion")
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        allWarningsAsErrors = true
    }
}

// The screen renders are images to look at, not assertions, so they run only when asked with -Prender.
val render = providers.gradleProperty("render").isPresent
tasks.withType<Test>().configureEach {
    if (render) {
        systemProperty("roborazzi.test.record", "true")
        filter.includeTestsMatching("*.ScreenRenders")
    } else {
        exclude("**/ScreenRenders*")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
}
