// Fontivago's Android apps: :app for the phone and :wear, the test app for the watch, which borrows part of :app's code and
// texts. What they do and how to install them: README.md at the repository root.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "fontivago"
include(":app")
include(":wear")
