plugins {
    // AGP 9 built-in Kotlin: never apply org.jetbrains.kotlin.android here.
    id("com.android.application")
}

android {
    namespace = "com.kaiwa.chat"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.kaiwa.chat"
        // Target device: KYOCERA NP902KC, Android 8.1 (API 27).
        minSdk = 27
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
        // For BuildConfig.VERSION_NAME: the About section reads it rather than repeating it.
        buildConfig = true
    }
}

// No networking or JSON libraries on purpose: HttpURLConnection and org.json are
// already on the device. Keeps the APK small and memory use low on a 1 GB phone.
dependencies {
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
}
