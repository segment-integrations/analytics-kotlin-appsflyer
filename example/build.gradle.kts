plugins {
    id("com.android.application")
    kotlin("android")
}

// Reads example/.env (KEY=VALUE, optional quotes, '#' comments) and falls back to env vars for CI.
val dotEnv: Map<String, String> = file(".env").takeIf { it.exists() }?.readLines()?.mapNotNull { raw ->
    val line = raw.trim().takeUnless { it.isEmpty() || it.startsWith("#") } ?: return@mapNotNull null
    val idx = line.indexOf('=').takeIf { it > 0 } ?: return@mapNotNull null
    line.substring(0, idx).trim() to line.substring(idx + 1).trim().removeSurrounding("\"").removeSurrounding("'")
}?.toMap().orEmpty()

fun envString(key: String): String {
    val value = dotEnv[key]?.takeIf { it.isNotEmpty() } ?: System.getenv(key) ?: ""
    return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

android {
    namespace = "com.appsflyer.segment.app"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.appsflyer.segment.app"
        minSdk = 21
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "AF_DEV_KEY", envString("AF_DEV_KEY"))
        buildConfigField("String", "SEGMENT_WRITE_KEY", envString("SEGMENT_WRITE_KEY"))
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":lib"))
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.segment.analytics.kotlin:android:1.27.0")
    implementation("com.appsflyer:af-android-sdk:7.1.0")
}
