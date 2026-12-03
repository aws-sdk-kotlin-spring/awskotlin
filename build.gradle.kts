plugins {
    // Shared Kotlin plugin versions for all modules (conventions apply them without versions).
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinPluginSerialization) apply false
}

// Shared conventions live in build-logic (plugin id: awskotlin.kotlin-library).
