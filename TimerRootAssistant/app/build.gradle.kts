plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.gongshui.timerrootassistant"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.gongshui.timerrootassistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 18
        versionName = "0.5.6-dev1"
        ndk { abiFilters += "arm64-v8a" }
    }
    sourceSets.getByName("main").jniLibs.srcDir(
        layout.buildDirectory.dir("generated/shizuku-jniLibs").get().asFile
    )
    packaging {
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

val copyShizukuStarter by tasks.registering(Copy::class) {
    val starterOutput = layout.projectDirectory.file(
        "../adbpairing/build/intermediates/cmake/debug/obj/arm64-v8a/libshizuku.so"
    )
    dependsOn(":adbpairing:externalNativeBuildDebug")
    from(starterOutput)
    into(layout.buildDirectory.dir("generated/shizuku-jniLibs/arm64-v8a"))
    doFirst {
        check(starterOutput.asFile.isFile) {
            "Shizuku starter executable was not produced by the native build"
        }
    }
}

tasks.matching { it.name == "mergeDebugJniLibFolders" }.configureEach {
    dependsOn(copyShizukuStarter)
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.10.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("io.github.robinpcrd:cupertino:3.3.0")
    implementation("dev.chrisbanes.haze:haze:2.2.0")
    implementation("dev.chrisbanes.haze:haze-glass:2.2.0")
    implementation("androidx.customview:customview:1.2.0")
    implementation(project(":api"))
    implementation(project(":provider"))
    implementation(project(":server"))
    implementation(project(":adbpairing"))
}
