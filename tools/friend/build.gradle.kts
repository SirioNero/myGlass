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

androidComponents {
    onVariants(selector().withBuildType("impostor")) { it.applicationId = "it.plancia.ha" }
}

dependencies {
    // As myGlass, for the music app that the friend may be: the same library, and nothing of media3.
    implementation(libs.androidx.media)
}
