import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.maven.publish)
}

android {
    namespace = "io.github.kamrul3288.networkinspector"
    compileSdk = libs.versions.android.compile.sdk.get().toInt()
    resourcePrefix = "ni_"

    defaultConfig {
        minSdk = libs.versions.android.min.sdk.get().toInt()
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
        // OkHttp 4.12, Fragment 1.6.2 and the Kotlin floors are deliberate compatibility floors, not stale.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "SimilarGradleDependency")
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
    // Optional at runtime: screen names come from AndroidX Fragment callbacks only if the app has Fragment.
    compileOnly(libs.androidx.fragment.compile)

    testImplementation(libs.okhttp.compile)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}

// Unit tests run against OkHttp 4.12 by default; CI repeats them with -PokhttpTestVersion=<5.x> to prove the
// same bytecode works on OkHttp 5.
providers.gradleProperty("okhttpTestVersion").orNull?.let { okhttpVersion ->
    configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") || it.name.endsWith("UnitTestCompileClasspath") }
        .configureEach {
            resolutionStrategy.eachDependency {
                if (requested.group == "com.squareup.okhttp3") useVersion(okhttpVersion)
            }
        }
}

// Coordinates come from gradle.properties (GROUP, VERSION_NAME, POM_*). Publishing needs mavenCentralUsername /
// mavenCentralPassword (Central Portal user token) and the signing key — see RELEASING.md. Never commit them.
mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
}
