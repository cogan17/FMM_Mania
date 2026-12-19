plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.cogan.fmmmania"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cogan.fmmmania"
        minSdk = 24
        targetSdk = 35
        versionCode = 6
        versionName = "0.6"
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("FMM_KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("FMM_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("FMM_KEY_ALIAS")
                keyPassword = System.getenv("FMM_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ks = System.getenv("FMM_KEYSTORE_FILE")
            if (ks != null && file(ks).exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        unitTests.all {
            it.systemProperty("fmm.saves", System.getenv("FMM_SAVES") ?: "")
            it.maxHeapSize = "1g"
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
