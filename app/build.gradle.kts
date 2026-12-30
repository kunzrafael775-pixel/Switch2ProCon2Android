plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val buildNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull() ?: 1
val releaseVersion = providers.environmentVariable("GITHUB_REF_NAME").orNull
    ?.takeIf { it.startsWith("v") }
    ?.removePrefix("v")
    ?: "1.0.0"

android {
    namespace = "de.switch2procon2android"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.switch2procon2android"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = releaseVersion
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
