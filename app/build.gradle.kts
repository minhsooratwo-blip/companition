plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.minhsoora.tracker.companion"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.minhsoora.tracker.companion"
        minSdk = 30 // Android 11, per spec
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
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
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    // Health Connect client - the ONLY supported way to read steps / heart
    // rate / sleep on modern Android; there is no Termux/shell equivalent.
    implementation("androidx.health.connect:connect-client:1.1.0-alpha07")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
