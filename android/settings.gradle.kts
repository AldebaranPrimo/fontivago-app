// Fontivago's Android app: a single module, :app. What it does and how to install it: README.md at the repository root.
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
