plugins {
    id("com.android.application")
}

android {
    namespace = "com.rightnow.anchors"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.rightnow.anchors"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "1")
    }

    signingConfigs {
        create("shared") {
            storeFile = file("../app/rightnow.keystore")
            storePassword = "rightnow"
            keyAlias = "rightnow"
            keyPassword = "rightnow"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
