plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// The launcher must target a recent Android to update itself silently, but only apps that target
// Android 9 (28) or lower may switch Wi-Fi on. This tiny app does just that, when the launcher asks.
// Its APK is packed inside the launcher (see app/build.gradle.kts), so it is not released separately.
android {
    namespace = "com.robertosclee.seniorlauncher.wifi"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.robertosclee.seniorlauncher.wifi"
        minSdk = 26
        targetSdk = 28 // must stay 28
        versionCode = 1
        versionName = "1"
    }

    // The same key as the launcher: the helper only listens to an app signed with its own key.
    signingConfigs {
        val ksPath = System.getenv("SIGNING_KEYSTORE")
        if (!ksPath.isNullOrBlank()) create("release") {
            storeFile = file(ksPath)
            storePassword = System.getenv("SIGNING_STORE_PASSWORD") ?: "android"
            keyAlias = System.getenv("SIGNING_KEY_ALIAS") ?: "androiddebugkey"
            keyPassword = System.getenv("SIGNING_KEY_PASSWORD") ?: "android"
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
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
        checkReleaseBuilds = false
    }
}
