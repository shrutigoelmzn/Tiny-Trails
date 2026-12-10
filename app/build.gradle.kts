plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.as.gaminghub.tiny_trails"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Debug mode ALWAYS uses official Google AdMob Test IDs to prevent invalid traffic
            val debugAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
            val debugInterstitialId = "ca-app-pub-3940256099942544/1033173712"
            val debugNativeId = "ca-app-pub-3940256099942544/2247696110"

            manifestPlaceholders["admobAppId"] = debugAdmobAppId
            buildConfigField("boolean", "AD_TEST_MODE", "true")
            buildConfigField("String", "ADMOB_APP_ID", "\"$debugAdmobAppId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$debugInterstitialId\"")
            buildConfigField("String", "ADMOB_NATIVE_ADVANCED_ID", "\"$debugNativeId\"")
        }
        release {
            // Release mode uses your production AdMob IDs (replace fallback strings or set env vars before Play Store upload)
            val releaseAdmobAppId = System.getenv("ADMOB_RELEASE_APP_ID")
                ?.takeIf { it.isNotBlank() }
                ?: "ca-app-pub-3940256099942544~3347511713"
            val releaseInterstitialId = System.getenv("ADMOB_RELEASE_INTERSTITIAL_ID")
                ?.takeIf { it.isNotBlank() }
                ?: "ca-app-pub-3940256099942544/1033173712"
            val releaseNativeId = System.getenv("ADMOB_RELEASE_NATIVE_ID")
                ?.takeIf { it.isNotBlank() }
                ?: "ca-app-pub-3940256099942544/2247696110"

            manifestPlaceholders["admobAppId"] = releaseAdmobAppId
            buildConfigField("boolean", "AD_TEST_MODE", "false")
            buildConfigField("String", "ADMOB_APP_ID", "\"$releaseAdmobAppId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$releaseInterstitialId\"")
            buildConfigField("String", "ADMOB_NATIVE_ADVANCED_ID", "\"$releaseNativeId\"")

            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.coil.compose)

    // Firebase AI Logic (Gemini Neural TTS) & App Check
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    implementation(libs.firebase.appcheck.recaptcha)
    implementation(libs.firebase.appcheck.debug)

    // Google Mobile Ads SDK (Families Self-Certified, configured strictly for child-directed G-rated ads)
    implementation(libs.play.services.ads)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
