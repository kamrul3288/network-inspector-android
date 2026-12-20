import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "io.github.kamrul3288.networkinspector.noop"
    compileSdk = libs.versions.android.compile.sdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.min.sdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

kotlin {
    explicitApi()
    // Consumers read this library's metadata with their own (possibly older) Kotlin compiler and get its
    // stdlib dependency: publish for the oldest supported Kotlin, not the one that builds it.
    coreLibrariesVersion = libs.versions.kotlinStdlib.get()
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        languageVersion = KotlinVersion.fromVersion(libs.versions.kotlinApi.get())
        apiVersion = KotlinVersion.fromVersion(libs.versions.kotlinApi.get())
    }
}

dependencies {
    // The host app brings OkHttp. Compiled against 4.12 so it runs on OkHttp 4.x and 5.x.
    compileOnly(libs.okhttp.compile)

}

// Coordinates come from gradle.properties (GROUP, VERSION_NAME, POM_*). Publishing needs mavenCentralUsername /
// mavenCentralPassword (Central Portal user token) and the signing key — see RELEASING.md. Never commit them.
mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
}
