import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * Release signing: CI and contributors build debug/release without secrets.
 * A local keystore.properties (git-ignored) supplies the upload key.
 * See docs/RELEASE_AR.md.
 */
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseKeystore = keystorePropertiesFile.exists()
if (hasReleaseKeystore) {
    listOf("storeFile", "storePassword", "keyAlias", "keyPassword").forEach { key ->
        if (keystoreProperties.getProperty(key).isNullOrBlank()) {
            throw GradleException("keystore.properties is missing '$key'")
        }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.sigma.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.sigma.browser"
        minSdk = 26
        targetSdk = 36
        versionCode = 39
        versionName = "0.38.0"

        // Blocklist update source. Empty in every ordinary build, and then the
        // settings row says "no source configured" instead of downloading from
        // nowhere. Supply both to enable it:
        //   -PsigmaBlocklistUrl=https://…/manifest.json -PsigmaBlocklistKey=<base64 X.509 RSA>
        // See docs/BLOCKLIST_AR.md.
        val blocklistUrl = (project.findProperty("sigmaBlocklistUrl") as String?).orEmpty()
        val blocklistKey = (project.findProperty("sigmaBlocklistKey") as String?).orEmpty()
        buildConfigField("String", "BLOCKLIST_URL", "\"$blocklistUrl\"")
        buildConfigField("String", "BLOCKLIST_PUBLIC_KEY", "\"$blocklistKey\"")

        // The app ships Arabic and English only. Without this, every AndroidX
        // and Material string in other languages is packaged and never shown.
        resourceConfigurations += listOf("ar", "en")
    }

    // Two engines, one codebase. "gecko" bundles GeckoView (privacy, ad blocker,
    // per-tab isolation, ~85 MB). "lite" uses the system WebView (~8 MB).
    flavorDimensions += "engine"
    productFlavors {
        create("gecko") {
            dimension = "engine"
        }
        create("lite") {
            dimension = "engine"
            applicationIdSuffix = ".lite"
            versionNameSuffix = "-lite"
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Without a keystore this falls back to debug signing so local
            // release builds work; Google Play rejects such artifacts.
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The dependency blob Play uses for auditing is not needed in a sideload build.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildFeatures {
        compose = true
        // The settings screen shows the real version from BuildConfig.
        buildConfig = true
    }

    // GeckoView ships native libraries for every ABI; splitting keeps each APK small.
    // ABI splits make small APKs for GitHub; an app bundle is a single artifact
    // where Play does the per-device splitting itself. Declaring both at once
    // makes AGP fail with "Multiple shrunk-resources files", so the bundle is
    // built with -PsigmaBundle=true (no splits), the APKs without it.
    val buildingBundle = project.hasProperty("sigmaBundle")

    splits {
        abi {
            isEnable = !buildingBundle
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            // Build metadata nothing reads at runtime.
            "META-INF/*.version",
            "META-INF/*.kotlin_module",
            "kotlin/**",
            "DebugProbesKt.bin",
        )
        // GeckoView stores ~130 MB of native code (libxul.so). The Android
        // default keeps .so files uncompressed, which made the download 180 MB.
        // Legacy packaging compresses them (~2x smaller APK) at the cost of
        // unpacking at install time — the right trade-off for a sideload build.
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:engine-api"))
    implementation(project(":feature:browser"))
    implementation(project(":feature:library"))
    implementation(project(":feature:settings"))

    // Exactly one engine lands in each APK; both satisfy the same contract.
    "geckoImplementation"(project(":core:engine"))
    "liteImplementation"(project(":core:engine-webview"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)

    debugImplementation(libs.compose.ui.tooling)
}
