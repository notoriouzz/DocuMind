plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    // KSP: genereert tijdens het bouwen de databasecode voor Room
    alias(libs.plugins.ksp)
    // Room-plugin: bewaart elk databaseschema en stelt het beschikbaar voor migratietests
    alias(libs.plugins.room)
}

// Room bewaart hier een beschrijving van elke databaseversie (nodig voor migraties; gaat mee in Git)
room {
    schemaDirectory("$projectDir/schemas")
}

android {
    namespace = "nl.documind.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "nl.documind.app"
        minSdk = 36
        targetSdk = 37
        // versionCode: geheel getal, moet bij elke uitgave omhoog. versionName: wat de gebruiker ziet (= Git-tag zonder "v").
        versionCode = 7
        versionName = "0.7.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Alleen 64-bit ARM (de S22+): native onderdelen (Tesseract) niet voor elke processorsoort meeleveren
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    lint {
        // De app is alleen voor de S22+ (arm64); Chromebook-ondersteuning (x86_64) is niet nodig
        disable += "ChromeOsAbiSupport"
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.tesseract4android)
    implementation(libs.litertlm.android)
    // Ingebouwde voorleesstem (5.8): sherpa-onnx 1.13.8 (Apache-2.0) van GitHub, alleen arm64; 2.x heeft geen espeak-ng meer (Piper werkt daar niet) (zie docs/LICENTIES.md)
    implementation(files("libs/sherpa-onnx-1.13.8-arm64.aar"))
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}