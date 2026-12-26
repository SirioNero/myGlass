plugins {
    alias(libs.plugins.android.application)
    // Not applied: that it is here gives Android's plugin the Kotlin of myGlass, and not one of its own.
    alias(libs.plugins.kotlin.android) apply false
}

android {
    namespace = "io.github.sirionero.myglass.friend"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.sirionero.myglass.friend"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "1"
        manifestPlaceholders["label"] = "Friend"
    }

    // The same app as two that myGlass must not believe, which the Preview signs with a key of their own: one that nobody
    // knows, and one that has the name of a source that myGlass knows.
    buildTypes {
        create("stranger") {
            initWith(getByName("release"))
            applicationIdSuffix = ".stranger"
            manifestPlaceholders["label"] = "Stranger"
        }
        create("impostor") {
            initWith(getByName("release"))
            manifestPlaceholders["label"] = "Impostor"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    lint {
        checkReleaseBuilds = false
    }
}

// Trial: what the true door of Plancia is written with.
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
}

androidComponents {
    onVariants(selector().withBuildType("impostor")) { it.applicationId = "it.plancia.ha" }
}
