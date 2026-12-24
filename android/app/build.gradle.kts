plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.tongpin.live"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.tongpin.live"
        minSdk = 26
        targetSdk = 34
        versionCode = 25
        versionName = "1.6.8.1"

        val configuredServerUrl = providers.gradleProperty("tongpinServerBaseUrl").orNull
            ?: "https://your-domain.example/tongpin"
        val escapedServerUrl = configuredServerUrl.replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "SERVER_BASE_URL", "\"$escapedServerUrl\"")
    }

    signingConfigs {
        getByName("debug") {
            // CI provides a fixed keystore via TONGPIN_KEYSTORE_PATH so that
            // Actions builds keep the same signature and can be installed
            // over locally built APKs. Without it, the default debug
            // keystore of the build machine is used.
            val keystorePath = System.getenv("TONGPIN_KEYSTORE_PATH")
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("TONGPIN_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("TONGPIN_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("TONGPIN_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.9.24")
}
