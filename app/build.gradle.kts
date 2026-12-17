import java.util.Properties

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

plugins {
    alias(libs.plugins.android.application)
    id("org.jetbrains.kotlin.android")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "app.project.kel7"
    compileSdk {
        version = release(37)
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    defaultConfig {
        // applicationId HARUS sama dengan package name di Play Console
        // (listing sudah dibuat dengan app.project.kel7 — package name Play
        // bersifat permanen dan tidak bisa diubah setelah app dibuat)
        applicationId = "app.project.kel7"
        minSdk = 27
        targetSdk = 37
        versionCode = 3
        versionName = "3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Fix keamanan S9: TURSO_HTTP_URL = URL proxy Cloudflare Worker, dan
        // TURSO_AUTH_TOKEN kini berisi APP_KEY (bukan token database Turso).
        // Token Turso yang asli hanya hidup sebagai secret server di worker —
        // jangan pernah mengisinya di local.properties.
        val tursoUrl = localProperties.getProperty("TURSO_HTTP_URL")?.trim() ?: ""
        val tursoToken = localProperties.getProperty("TURSO_AUTH_TOKEN")?.trim() ?: ""
        if (tursoUrl.isBlank() || tursoToken.isBlank()) {
            throw GradleException(
                "TURSO_HTTP_URL / TURSO_AUTH_TOKEN tidak ditemukan atau kosong di local.properties! " +
                        "Pastikan file local.properties terisi konfigurasi Turso sebelum me-build project."
            )
        }
        buildConfigField("String", "TURSO_HTTP_URL", "\"$tursoUrl\"")
        buildConfigField("String", "TURSO_AUTH_TOKEN", "\"$tursoToken\"")
    }

    buildTypes {
        release {
            isDebuggable = false
            // Fix keamanan S7: R8/minify aktif di release — shrink + obfuscate
            // (nama class/method diacak) supaya hasil reverse-engineering APK jauh
            // lebih sulit. Aturan keep tambahan ada di proguard-rules.pro.
            optimization {
                enable = true
            }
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

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    // Backdrop blur navbar floating (liquid glass)
    implementation(libs.haze)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.9")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Jetpack DataStore
    implementation("androidx.datastore:datastore-preferences:1.3.0")

    // Room Database (menggunakan KSP)
    val roomVersion = "2.7.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Jadwal salat, lokasi GPS, dan penjadwalan notifikasi
    implementation("com.batoulapps.adhan:adhan2:0.0.6")
    implementation("com.google.android.gms:play-services-location:21.4.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}