plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.gongshui.timerrootassistant"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.gongshui.timerrootassistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0-dev1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation(project(":server"))
}
