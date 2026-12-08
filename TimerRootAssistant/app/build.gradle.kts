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
        versionCode = 5
        versionName = "0.4.0-dev2"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(project(":api"))
    implementation(project(":provider"))
    implementation(project(":server"))
    implementation(project(":adbpairing"))
}
