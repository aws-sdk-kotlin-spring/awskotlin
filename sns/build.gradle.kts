plugins {
    id("awskotlin.kotlin-library")
    id("org.jetbrains.kotlin.plugin.serialization")
}


dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSns)
    api(libs.awsSdkKotlinSqs)
    api(project(":model"))
    compileOnly(project(":sqs"))
    implementation(libs.bundles.kotlin)
    implementation(libs.kotlinxSerializationJson)
    testImplementation(project(":sqs"))
    testImplementation(libs.awsSdkKotlinSqs)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testImplementation(libs.bundles.testcontainers)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
