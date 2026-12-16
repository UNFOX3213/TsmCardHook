plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.operit.tsmcardhook"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    defaultConfig {
        applicationId = "com.operit.tsmcardhook"
        minSdk = 33
        targetSdk = 35
        versionCode = 16
        versionName = "2.5"
    }
    buildFeatures {
        compose = true
    }
    signingConfigs {
        create("owndebug") {
            storeFile = rootProject.file("debug.jks")
            storePassword = "android"
            keyAlias = "k"
            keyPassword = "android"
        }
    }
    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("owndebug")
        }
        getByName("release") {
            signingConfig = signingConfigs.getByName("owndebug")
            isMinifyEnabled = false
        }
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation:1.12.1")
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-icons:0.9.4")
    implementation("com.vanniktech:android-image-cropper:4.6.0")
    compileOnly(files("../libs/api-82.jar"))
}