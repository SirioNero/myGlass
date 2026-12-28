// Only to try (ci/try-music…): the probe, a small app that asks Xonos what myGlass asks it. Built by try-music.yml beside a
// Xonos, with Xonos's own Gradle and plugin; never in the Build of myGlass.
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
rootProject.name = "probe"
