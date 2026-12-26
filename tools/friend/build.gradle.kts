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
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    lint {
        checkReleaseBuilds = false
    }
}
