// Attention : Code généré par IA
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.miai.orbittouch"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.miai.orbittouch"
        minSdk = 29
        targetSdk = 35
        versionCode = 8
        versionName = "0.3.1"
    }

    // Signature de débogage explicite : sans elle, Gradle peut générer sa
    // propre clé au lieu d'utiliser celle restaurée en CI, et l'APK devient
    // incompatible avec l'app déjà installée. Si le fichier est absent
    // (poste de développement), le comportement par défaut est conservé.
    signingConfigs {
        getByName("debug") {
            val keystorePath = System.getenv("ORBIT_DEBUG_KEYSTORE")
                ?: "${System.getProperty("user.home")}/.android/debug.keystore"
            if (java.io.File(keystorePath).isFile) {
                storeFile = file(keystorePath)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
                storeType = "JKS"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
}
