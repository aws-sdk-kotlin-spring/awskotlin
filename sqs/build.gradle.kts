plugins {
    id("awskotlin.kotlin-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}


dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSqs)
    api(project(":model"))
    implementation(libs.bundles.kotlin)
    implementation(libs.bundles.spring)
    implementation(libs.kotlinReflect)
    testImplementation(libs.kotlinxSerializationJson)
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
