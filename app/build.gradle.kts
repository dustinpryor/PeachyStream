import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    if (versionPropsFile.exists()) {
        versionPropsFile.inputStream().use { load(it) }
    }
}

val isReleaseBuild = gradle.startParameter.taskNames.any { task ->
    task.contains("Release", ignoreCase = true) &&
        (task.contains("assemble", ignoreCase = true) || task.contains("bundle", ignoreCase = true))
}
val skipVersionBump = project.hasProperty("skipVersionBump")

var appVersionMajor = versionProps.getProperty("VERSION_MAJOR", "1").toInt()
var appVersionMinor = versionProps.getProperty("VERSION_MINOR", "0").toInt()
var appVersionPatch = versionProps.getProperty("VERSION_PATCH", "0").toInt()
var appVersionCode = versionProps.getProperty("VERSION_CODE", "1").toInt()

if (isReleaseBuild && !skipVersionBump) {
    appVersionPatch += 1
    appVersionCode += 1
    versionProps.setProperty("VERSION_MAJOR", appVersionMajor.toString())
    versionProps.setProperty("VERSION_MINOR", appVersionMinor.toString())
    versionProps.setProperty("VERSION_PATCH", appVersionPatch.toString())
    versionProps.setProperty("VERSION_CODE", appVersionCode.toString())
    versionPropsFile.outputStream().use { out ->
        versionProps.store(out, "PeachyStream release version (auto-incremented on release builds)")
    }
    println("Bumped PeachyStream release version to v$appVersionMajor.$appVersionMinor.$appVersionPatch (code $appVersionCode)")
}

val appVersionName = "$appVersionMajor.$appVersionMinor.$appVersionPatch"

android {
    namespace = "com.peachystream.iptv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.peachystream.iptv"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val releaseKeystorePath = System.getenv("PEACHY_KEYSTORE_PATH")
    val hasReleaseSigning = !releaseKeystorePath.isNullOrBlank() && file(releaseKeystorePath).exists()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = System.getenv("PEACHY_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("PEACHY_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("PEACHY_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Core & Lifecycle
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Compose UI & Material 3
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Media3 (ExoPlayer) for Live TV (HLS/MPEG-TS/DASH/RTSP) & VOD
    val media3Version = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-exoplayer-dash:$media3Version")
    implementation("androidx.media3:media3-exoplayer-rtsp:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-datasource-okhttp:$media3Version")
    // Software FFmpeg audio decoder for AC-3, E-AC-3, Atmos/JOC, DTS, TrueHD, MP2, FLAC, Opus, etc.
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.5.0+1")

    // Room Database
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // DataStore Preferences & Background WorkManager
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Networking & Serialization
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Image Loading (Channel logos, VOD posters, Sports team badges)
    implementation("io.coil-kt:coil-compose:2.7.0")
    // QR Code matrix generator for Simkl TV/remote device linking
    implementation("com.google.zxing:core:3.5.3")

    // Unit Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("org.json:json:20240303")
    testImplementation("xmlpull:xmlpull:1.1.3.1")
    testImplementation("net.sf.kxml:kxml2:2.3.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
