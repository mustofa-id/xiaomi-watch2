plugins {
    alias(libs.plugins.android.application)
}

android {
    enableKotlin = false

    namespace = "id.mustofa.app.qrtile"
    compileSdk = 36
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "id.mustofa.app.qrtile"
        minSdk = 33
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.wear.tiles)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
}
