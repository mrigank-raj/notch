import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// Release signing (P83): the key and its passwords live outside the repo, in ~/notch-release/keystore.properties.
// Without that file, release builds are simply unsigned; nothing secret is ever committed.
val releaseKeys = Properties().apply {
    val f = file(System.getProperty("user.home") + "/notch-release/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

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
        versionCode = 2
        versionName = "1.0"
    }

    signingConfigs {
        if (releaseKeys.containsKey("storeFile")) create("release") {
            storeFile = file(releaseKeys.getProperty("storeFile"))
            storePassword = releaseKeys.getProperty("storePassword")
            keyAlias = releaseKeys.getProperty("keyAlias")
            keyPassword = releaseKeys.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false // no shrinking: nothing to gain at 1.4 MB, and no risk of stripping code
            isDebuggable = false    // app data can't be read with developer tools (P83)
            signingConfig = signingConfigs.findByName("release")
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
