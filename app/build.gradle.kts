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
        versionCode = 6
        versionName = "0.5.1"
    }

    signingConfigs {
        create("release") {
            // Release signing comes only from environment variables. The workflow
            // writes the keystore to a temporary file outside the repo and passes
            // its path and passwords from GitHub Actions secrets. No keystore and
            // no password fallback live in this repository. Without these values
            // a release build fails.
            val keystorePath = System.getenv("BUFFY_KEYS_KEYSTORE_FILE")
            val storePasswordEnv = System.getenv("BUFFY_KEYS_STORE_PASSWORD")
            val keyAliasEnv = System.getenv("BUFFY_KEYS_KEY_ALIAS")
            val keyPasswordEnv = System.getenv("BUFFY_KEYS_KEY_PASSWORD")
            if (!keystorePath.isNullOrBlank()) storeFile = file(keystorePath)
            if (!storePasswordEnv.isNullOrBlank()) storePassword = storePasswordEnv
            if (!keyAliasEnv.isNullOrBlank()) keyAlias = keyAliasEnv
            if (!keyPasswordEnv.isNullOrBlank()) keyPassword = keyPasswordEnv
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
