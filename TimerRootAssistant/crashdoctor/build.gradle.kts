plugins {
    id("com.android.application")
}
android {
    namespace = "com.gongshui.crashdoctor"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.gongshui.crashdoctor"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    // Use the official Maven Central artifacts so this standalone app does not
    // configure/build the entire Shizuku source tree.
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
