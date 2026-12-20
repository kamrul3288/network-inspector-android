plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.kamrul3288.networkinspector.sample"
    compileSdk = libs.versions.android.compile.sdk.get().toInt()

    defaultConfig {
        applicationId = "io.github.kamrul3288.networkinspector.sample"
        minSdk = libs.versions.android.min.sdk.get().toInt()
        targetSdk = libs.versions.android.target.sdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
        // A shrunk, non-debuggable build that still carries the real inspector — like a "dev release"/QA
        // build. Proves the library works under R8 full mode.
        create("qa") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            applicationIdSuffix = ".qa"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // How a single-module app without flavors wires it: the real inspector in debug, the no-op in release.
    debugImplementation(project(":network-inspector"))
    releaseImplementation(project(":network-inspector-no-op"))
    "qaImplementation"(project(":network-inspector"))

    implementation(libs.okhttp.latest)
}
