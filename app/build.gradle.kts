plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.emran.kereta"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.emran.kereta"
        minSdk = 26          // Galaxy Tab A8 (SM-X205) = Android 14 (API 34)
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    // Kunci tetap (dalam repo) supaya APK baru boleh "update" atas yang lama.
    signingConfigs {
        create("kereta") {
            storeFile = file("kereta.keystore")
            storePassword = "android"
            keyAlias = "kereta"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("kereta")
        }
        debug {
            signingConfig = signingConfigs.getByName("kereta")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
