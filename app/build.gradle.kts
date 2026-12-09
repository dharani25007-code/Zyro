plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()

android {
    namespace = "com.dharani.gitstreak"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.dharani.gitstreak"
        minSdk = 26
        targetSdk = 34
        versionCode = (ciRunNumber ?: 2).coerceAtLeast(2)
        versionName = "2.0.${ciRunNumber ?: 0}"
    }
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.work:work-runtime:2.9.1")
    testImplementation("junit:junit:4.13.2")
}
