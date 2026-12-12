plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "pt.galinheiro"
    compileSdk = 34
    defaultConfig {
        applicationId = "pt.galinheiro"
        minSdk = 26
        targetSdk = 34
        versionCode = 45
        versionName = "4.14"
        // o GitHub indica o dono do repositorio durante a compilacao
        buildConfigField("String", "DONO", "\"" + (System.getenv("GITHUB_REPOSITORY_OWNER") ?: "") + "\"")
    }
    buildFeatures { buildConfig = true }
    signingConfigs {
        create("fixa") {
            storeFile = file("galinheiro.keystore")
            storePassword = "galinheiro123"
            keyAlias = "galinheiro"
            keyPassword = "galinheiro123"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("fixa") }
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("androidx.webkit:webkit:1.11.0")
}
