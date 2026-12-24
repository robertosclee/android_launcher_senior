plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Version code = number of commits, so every build from a newer commit is a higher version
// (needed for the in-app updater). Same number locally and on GitHub Actions.
val gitCommitCount: Int = runCatching {
    providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
        .standardOutput.asText.get().trim().toInt()
}.getOrDefault(1)

android {
    namespace = "com.robertosclee.seniorlauncher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.robertosclee.seniorlauncher"
        minSdk = 26
        // Android 17 only lets the app update itself silently when it targets 35 or higher (each new
        // Android asks for one more, see Updater.silentTargetSdk). The :wifihelper app must stay on 28.
        targetSdk = 35
        versionCode = gitCommitCount
        versionName = "1.$gitCommitCount"
    }

    signingConfigs {
        // GitHub Actions passes the keystore in through environment variables. It is the same
        // key as the PC's debug key, so updates install over the app that is already on the phone.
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
        checkReleaseBuilds = false
    }
}

// Pack the Wi-Fi helper app into the assets, so it can be installed from the launcher's settings.
abstract class PackWifiHelper : DefaultTask() {
    @get:InputDirectory
    abstract val apkFolder: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun pack() {
        val apk = apkFolder.get().asFile.listFiles().orEmpty().single { it.extension == "apk" }
        apk.copyTo(output.file("wifi-helper.apk").get().asFile, overwrite = true)
    }
}
val packWifiHelper = tasks.register<PackWifiHelper>("packWifiHelper") {
    dependsOn(":wifihelper:assembleRelease")
    apkFolder.set(project(":wifihelper").layout.buildDirectory.dir("outputs/apk/release"))
}
androidComponents {
    onVariants { it.sources.assets?.addGeneratedSourceDirectory(packWifiHelper, PackWifiHelper::output) }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    // Photos with the SOS alert.
    val camerax = "1.4.2"
    implementation("androidx.camera:camera-core:$camerax")
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
}
