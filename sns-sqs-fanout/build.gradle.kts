plugins {
    id("awskotlin.kotlin-library")
}


dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(project(":sns"))
    api(libs.awsSdkKotlinSqs)
    implementation(libs.bundles.kotlin)
    testImplementation(project(":sqs"))
    testImplementation(libs.kotlinxSerializationJson)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testImplementation(libs.bundles.testcontainers)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
