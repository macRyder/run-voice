import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    kotlin("android")
}

// Set RUN_VOICE_SIGNING to a properties file outside this repository to sign release builds.
val signing = System.getenv("RUN_VOICE_SIGNING")?.let { path ->
    Properties().apply { file(path).inputStream().use(::load) }
}

android {
    namespace = "dev.runvoice"
    compileSdk = 36
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "dev.runvoice"
        minSdk = 30 // Fitbit Air itself needs Android 11
        targetSdk = 36 // 37 mutes speech unless the user opened the app first
        versionCode = 2
        versionName = "0.2.0"
    }

    signingConfigs {
        if (signing != null) create("release") {
            storeFile = file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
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

dependencies {
    testImplementation("junit:junit:4.13.2")
}
