plugins {
    id("com.android.application") version "8.11.1"
}

android {
    namespace = "io.github.sirionero.myglass.probe"
    compileSdk = 36

    defaultConfig {
        // The name of myGlass, so that Xonos takes it for myGlass once it knows the key of the probe (try-music.yml).
        applicationId = "io.github.sirionero.myglass"
        minSdk = 28
        targetSdk = 34
        // 801 is the 0.8.1, which waits 15 s; 800 the 0.8.0, which waits 3. Xonos reads it when nothing else is said.
        versionCode = (findProperty("probeVersion") as String?)?.toInt() ?: 801
        versionName = "probe"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
    }
}

dependencies {
    // As myGlass: the search of an app of music goes through MediaBrowserCompat.
    implementation("androidx.media:media:1.7.1")
}
