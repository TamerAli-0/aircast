import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Load local.properties for secret keys (GOOGLE_WEB_CLIENT_ID etc.)
val localProps = Properties()
val localPropsFile = rootProject.file("local.properties")
if (localPropsFile.exists()) localProps.load(localPropsFile.inputStream())

android {
    namespace = "com.aircast.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.aircast.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // TODO: Set GOOGLE_WEB_CLIENT_ID in local.properties before testing sign-in
        // Get it from: Google Cloud Console → APIs & Services → Credentials → OAuth client ID → Web application
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            "\"${localProps.getProperty("GOOGLE_WEB_CLIENT_ID", "PLACEHOLDER_NOT_SET")}\""
        )
        // TODO: Register this product ID in Play Console → Monetize → Products → Subscriptions
        buildConfigField(
            "String",
            "BILLING_PRODUCT_ID_PREMIUM_MONTHLY",
            "\"premium_monthly\""
        )
        // TODO: Register custom receiver at cast.google.com/u/0/publish/ and set CAST_APP_ID in local.properties
        // Falls back to CC1AD845 (default receiver) so the app compiles before registration
        buildConfigField(
            "String",
            "CAST_APP_ID",
            "\"${localProps.getProperty("CAST_APP_ID", "CC1AD845")}\""
        )
        // TODO: Create free OpenSubtitles account at opensubtitles.com → Settings → API Consumer
        // Then set OPENSUBTITLES_API_KEY=your_key in local.properties
        // Free tier: 40 searches/10s, 20 downloads/day
        buildConfigField(
            "String",
            "OPENSUBTITLES_API_KEY",
            "\"${localProps.getProperty("OPENSUBTITLES_API_KEY", "")}\""
        )
        // TODO: Register at developer.spotify.com → Dashboard → Create App
        // Set SPOTIFY_CLIENT_ID in local.properties
        // Redirect URI must match: aircast://spotify-auth
        buildConfigField(
            "String",
            "SPOTIFY_CLIENT_ID",
            "\"${localProps.getProperty("SPOTIFY_CLIENT_ID", "")}\""
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Room DB
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Compose BOM
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.animation)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    // Navigation + Hilt Navigation
    implementation(libs.navigation.compose)
    implementation(libs.hilt.navigation.compose)

    // Haze glassmorphism
    implementation(libs.haze)

    // DataStore
    implementation(libs.datastore.preferences)

    // Credentials (Google Sign-In)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.googleid)

    // Billing
    implementation(libs.billing.ktx)

    // AdMob
    implementation(libs.play.services.ads)

    // Serialization
    implementation(libs.kotlinx.serialization.json)

    // Media3 (individual libs, no BOM available)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)
    implementation(libs.media3.cast)

    // ConnectSDK — multi-protocol casting (Phase 18)
    implementation(libs.connectsdk)

    // OkHttp (stub for Phase 2)
    implementation(libs.okhttp)

    // Coil (stub for Phase 2)
    implementation(libs.coil.compose)
    implementation(libs.coil.video)

    // Palette — used by ambient Now Playing screen (Phase 8)
    implementation("androidx.palette:palette:1.0.0")

    // Spotify App Remote SDK (v2 — music integration)
    // NOTE: Using local stubs. Replace with real AAR from developer.spotify.com when ready.
    // implementation("com.github.spotify:android-sdk:v0.8.0-appremote_v2.1.0-auth")
    implementation("com.google.code.gson:gson:2.11.0")

    // SMB/NAS file browsing (v2 — ADV-03)
    implementation("eu.agno3.jcifs:jcifs-ng:2.1.10")

    // NanoHTTPD — local subtitle file HTTP server (Phase 6)
    implementation(libs.nanohttpd)

    // GeckoView — replaces WebView with Gecko engine (Phase 4)
    implementation("org.mozilla.geckoview:geckoview:136.0.20250310180126")

    // AndroidX Core
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.activity.compose)

    // LeakCanary — disabled, eats RAM on low-end devices and pops up over the app
    // debugImplementation(libs.leakcanary)

    // Unit tests
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.room.testing)

    // Instrumented tests
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.room.testing)
}
