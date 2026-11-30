plugins {
    id("com.android.application") version "8.13.0" apply false
    kotlin("android") version "2.1.21" apply false
    kotlin("jvm") version "2.1.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21" apply false
}

// Scope reproducible archive settings to the two internal JVM modules.
configure(listOf(project(":core:hardware"), project(":core:animation"))) {
    tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
