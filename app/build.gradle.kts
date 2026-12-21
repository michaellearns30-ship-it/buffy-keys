plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.buffy.keys"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.buffy.keys"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("keystore/buffy-keys.p12")
            storePassword = System.getenv("BUFFY_KEYS_STORE_PASSWORD") ?: "buffyKeys2026"
            keyAlias = System.getenv("BUFFY_KEYS_KEY_ALIAS") ?: "buffy-keys"
            keyPassword = System.getenv("BUFFY_KEYS_KEY_PASSWORD") ?: "buffyKeys2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
