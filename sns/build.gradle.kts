plugins {
    id("awskotlin.kotlin-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}


dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSns)
    compileOnly(project(":sqs"))
    implementation(libs.bundles.kotlin)
    implementation(libs.kotlinxSerializationJson)
    testImplementation(project(":sqs"))
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
