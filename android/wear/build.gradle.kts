// The watch app (Wear OS 4 and later, round screen): a test app with a single screen, the map with the three nearest fountains;
// a tap on a drop starts Google Maps on the watch. It downloads the fountains by itself and does not talk to the phone.
// It is not a copy of the phone app: at build time it takes from :app the files listed below, unchanged, so the map, the drops
// and the texts stay the same as on the phone. A change to one of them in :app also reaches the watch, and if it no longer
// builds here the tests of the whole project fail.
// Same package name as the phone app, as Google Play asks of a watch version of the same app.

plugins {
    id("com.android.application")
}

// The :app files the watch uses, relative to app/src/main/java/it/marcopreti/fontivago/. FountainStore needs Osm.USER_AGENT:
// the watch has its own Osm, with only that.
val phoneCode = listOf(
    "Fountain.java", "GridCell.java", "FountainStore.java", "FountainMap.java", "FanOut.java", "Framing.java",
    "MapActivity.java")
// And the resources, relative to app/src/main/res/: the texts in both languages, the colours of the drops and the icon.
val phoneResources = listOf(
    "values/strings.xml", "values-it/strings.xml", "values/colors.xml",
    "drawable/ic_launcher_foreground.xml", "mipmap-anydpi/ic_launcher.xml")

// Copies the listed files, keeping their sub-folders, into a folder of this module's build output.
abstract class CopyFromPhoneApp : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val from: DirectoryProperty

    @get:Input
    abstract val files: ListProperty<String>

    @get:OutputDirectory
    abstract val into: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = into.get().asFile
        out.deleteRecursively()
        for (name in files.get()) {
            from.file(name).get().asFile.copyTo(out.resolve(name))
        }
    }
}

val copyPhoneCode = tasks.register<CopyFromPhoneApp>("copyPhoneCode") {
    from.set(rootProject.layout.projectDirectory.dir("app/src/main/java"))
    files.set(phoneCode.map { "it/marcopreti/fontivago/$it" })
    into.set(layout.buildDirectory.dir("generated/phone/java"))
}
val copyPhoneResources = tasks.register<CopyFromPhoneApp>("copyPhoneResources") {
    from.set(rootProject.layout.projectDirectory.dir("app/src/main/res"))
    files.set(phoneResources)
    into.set(layout.buildDirectory.dir("generated/phone/res"))
}

android {
    namespace = "it.marcopreti.fontivago"
    compileSdk = 37

    defaultConfig {
        applicationId = "it.marcopreti.fontivago"
        minSdk = 33   // Wear OS 4
        targetSdk = 37
        // Its own numbers, for the test app only. For Google Play the watch version needs a versionCode different from
        // the phone's: to be decided when it goes there.
        versionCode = 1
        versionName = "0.1.0"
        // The name under the icon. It is set here and not in the texts: those taken from :app would win over the ones of
        // the debug build.
        manifestPlaceholders["appName"] = "Fontivago"

        // MapLibre's native code for the processors of watches: older ones are 32-bit, and since 15/09/2026 Google Play
        // also requires the 64-bit one for Wear OS.
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    buildTypes {
        // "Fontivago prova", like the phone's: it installs next to a future Play Store version.
        debug {
            applicationIdSuffix = ".prova"
            manifestPlaceholders["appName"] = "Fontivago prova"
        }
    }

    // BuildConfig.VERSION_NAME goes into the name the app gives the servers it calls (Osm.USER_AGENT).
    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.java?.addGeneratedSourceDirectory(copyPhoneCode, CopyFromPhoneApp::into)
        variant.sources.res?.addGeneratedSourceDirectory(copyPhoneResources, CopyFromPhoneApp::into)
    }
}

dependencies {
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    testImplementation("junit:junit:4.13.2")
}
