plugins {
    id("awskotlin.kotlin-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    implementation(libs.bundles.kotlin)
    implementation(libs.kotlinReflect)
    api(libs.kotlinxSerializationJson)
    compileOnly(libs.bundles.jackson)
    testImplementation(libs.bundles.jackson)
    testImplementation(libs.bundles.kotlintest)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
