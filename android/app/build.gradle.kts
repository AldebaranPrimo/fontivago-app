// The app module: Java only and a single library, MapLibre for the map (13.8.0 = latest stable release on 15/12/2026).
// JUnit and org.json are only for the tests of the pure logic: on the phone org.json is already part of Android.
// minSdk 33 (Android 13): below 33 more code would be needed. The code must not call anything newer than that without a
// check: `gradlew lintDebug` reports it as NewApi (on 23/12/2026 Files.readString/writeString, which need Android 16, and
// Stream.toList were replaced for this reason).
import java.util.Properties

plugins {
    id("com.android.application")
}

// Upload key for Google Play, in segreti/ (excluded from git). Without that file everything builds except "play".
val playKeyFile = rootProject.file("../segreti/firma-play.properties")
val playKey = Properties().apply { if (playKeyFile.exists()) playKeyFile.inputStream().use { load(it) } }

android {
    namespace = "it.marcopreti.fontivago"
    compileSdk = 37

    defaultConfig {
        applicationId = "it.marcopreti.fontivago"
        minSdk = 33
        targetSdk = 37
        versionCode = 13
        versionName = "0.10.0"

        // MapLibre ships native code for four processor types: only the phone's one is kept.
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        if (playKeyFile.exists()) create("play") {
            storeFile = playKeyFile.resolveSibling(playKey.getProperty("storeFile"))
            storePassword = playKey.getProperty("password")
            keyAlias = playKey.getProperty("keyAlias")
            keyPassword = playKey.getProperty("password")
        }
    }

    buildTypes {
        // "Fontivago prova" (the name is in src/debug): it has its own package, so it installs next to the Play Store one,
        // which a package built on the PC cannot replace.
        debug {
            applicationIdSuffix = ".prova"
        }
        // For updating from the PC the app installed from the PC: this machine's development key is enough.
        release {
            signingConfig = signingConfigs.getByName("debug")
        }
        // For the Play Store (bundlePlay), which rejects the development key. Google re-signs the app with its own key: the
        // one installed from the PC does not update from the Play Store, it must be uninstalled first.
        create("play") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.findByName("play")
        }
    }

    // BuildConfig.VERSION_NAME goes into the name the app gives the servers it calls (Osm.USER_AGENT).
    buildFeatures {
        buildConfig = true
    }

    // Android lists the app's languages in its settings (Apps > Fontivago > Language), from the values-* folders plus the
    // default one named in res/resources.properties.
    androidResources {
        generateLocaleConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
}
