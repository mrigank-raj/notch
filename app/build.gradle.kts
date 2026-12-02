import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mrigank.notch"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mrigank.notch"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-m1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// No app dependencies on purpose: see docs/ARCHITECTURE.md "Libraries". JUnit is test-only, not in the APK.
dependencies {
    testImplementation("junit:junit:4.13.2")
}
