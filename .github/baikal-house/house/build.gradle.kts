import org.gradle.api.tasks.testing.logging.TestExceptionFormat

// The door of Plancia as it is on its branch, with the Kotlin Plancia has, on a computer: all of it but what needs Android,
// with the real Wire (OkHttp, as in Plancia), and its own tests next to the one that talks to the real house.
plugins {
    kotlin("jvm") version "2.0.21"
}

/** The tree of Plancia, cloned by the workflow. */
val plancia: String = providers.gradleProperty("plancia").get()

kotlin {
    jvmToolchain(17)
}

sourceSets {
    main {
        kotlin {
            srcDir("$plancia/app/src/main/java/it/plancia/ha/door")
            exclude("**/Door.kt", "**/DoorCard.kt", "**/AndroidPhone.kt")
        }
    }
    test {
        kotlin {
            srcDir("$plancia/app/src/test/java/it/plancia/ha/door")
        }
        resources {
            srcDir("$plancia/app/src/test/resources")
        }
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // On a phone org.json is Android's; on a computer it is this library, with the same classes.
    implementation("org.json:json:20240303")
    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    // The tests of the door read the resources of Plancia from its app folder, as they do there.
    workingDir = file("$plancia/app")
    // It talks to the house of this run: nothing to keep from one run to the next.
    outputs.upToDateWhen { false }
    // The words of the report are Italian, with accents and quotes.
    jvmArgs("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
    testLogging {
        events("passed", "failed", "skipped")
        showStandardStreams = true
        exceptionFormat = TestExceptionFormat.FULL
    }
}
