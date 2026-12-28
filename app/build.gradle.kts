import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The signing key is never in the repository. This file is for whoever builds at home with a key of their own: the
// Release workflow signs after the build, so that Gradle never sees the key of myGlass.
val key = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

/** 1.2.3 is 10203, so that the number Android compares grows with the version. As in .github/release.sh. */
fun versionCodeOf(name: String): Int {
    val parts = Regex("""(0|[1-9]\d{0,4})\.(0|[1-9]\d?)\.(0|[1-9]\d?)""").matchEntire(name)?.destructured
        ?: throw GradleException("versionName is \"$name\": it must be X.Y.Z, with Y and Z from 0 to 99, such as 1.4.12")
    val (major, minor, patch) = parts
    return major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt()
}

android {
    namespace = "io.github.sirionero.myglass"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.sirionero.myglass"
        // Android 13: the first one that lets an app draw with its own shaders.
        minSdk = 33
        targetSdk = 37
        // The version is written only here. A Release has it as its tag, with a "v" before it.
        versionName = "0.9.0"
        versionCode = versionCodeOf(versionName!!)
        manifestPlaceholders["appLabel"] = "myGlass"
    }

    signingConfigs {
        if (key.getProperty("storeFile") != null) {
            create("release") {
                storeFile = rootProject.file(key.getProperty("storeFile"))
                storePassword = key.getProperty("storePassword")
                keyAlias = key.getProperty("keyAlias")
                keyPassword = key.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            // Ours keeps the names of what goes from an app to another inside a Parcel, and of what is thrown: see proguard-rules.pro.
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            // Its own package, so that it installs beside a release.
            applicationIdSuffix = ".dev"
            signingConfigs.findByName("release")?.let { signingConfig = it }
            manifestPlaceholders["appLabel"] = "myGlass Dev"
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    androidResources {
        // The icons of the apps to download are WebP already, and each is read where it is in the APK: see search/PackedIcons.kt.
        noCompress += "fdroid-icons.pack"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // Google's encrypted list of dependencies: nobody else can read it, and F-Droid refuses it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        abortOnError = false
    }
}

// What the tests read besides the code. Gradle can't know: without this, a theme or a license that is broken finds the
// tests already passed, in the cache; and so do the words of a screen, which change without the code (the tests of the
// words of the house and of the events), the manifest, the README and the pact with Plancia. The code itself is here because
// some tests read it as it is written.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets").withPropertyName("assets").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("src/main/res").withPropertyName("words").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("src/main/java").withPropertyName("written").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("src/main/AndroidManifest.xml").withPropertyName("manifest").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("build.gradle.kts").withPropertyName("build").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("../README.md").withPropertyName("readme").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("../README.it.md").withPropertyName("readmeItalian").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("../docs/SOURCES.md").withPropertyName("pact").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("../LICENSE").withPropertyName("license").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("../licenses").withPropertyName("licenses").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("proguard-rules.pro").withPropertyName("rules").withPathSensitivity(PathSensitivity.RELATIVE)
    // In the log of a build: those that ran, one by one, or none of them if they came from the cache.
    testLogging.events("passed", "skipped", "failed")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.media)
    testImplementation(libs.junit)
}
