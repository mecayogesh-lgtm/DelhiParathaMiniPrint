plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "in.delhiparatha.miniprint"
    compileSdk = 35
    defaultConfig {
        applicationId = "in.delhiparatha.miniprint"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1-test"
    }
}
