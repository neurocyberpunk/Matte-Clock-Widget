import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// keystore.properties names the key for releases: file, alias, password. Without it the debug key
// of this computer signs.
val key =
    rootProject
        .file("keystore.properties")
        .takeIf { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }

android {
    namespace = "app.softclock"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.softclock"
        minSdk = 33
        targetSdk = 35
        versionCode = 8
        versionName = "1.3.4"
    }
    // The same key must sign every later version, or the phone refuses to update the app. It stays
    // out of the repository.
    signingConfigs {
        if (key != null)
            create("own") {
                storeFile = rootProject.file(key.getProperty("file"))
                storePassword = key.getProperty("password")
                keyAlias = key.getProperty("alias")
                keyPassword = key.getProperty("password")
            }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs[if (key != null) "own" else "debug"]
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxParallelForks = 4
                it.maxHeapSize = "1400m"
                it.testLogging {
                    events("passed", "failed", "skipped")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                    showStackTraces = false
                }
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2",
                )
                it.systemProperty("robolectric.dependency.repo.id", "mirror")
            }
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
