plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
}

base { archivesName.set("awskotlin-sns") }

dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSns)
    api(libs.awsSdkKotlinSqs)
    implementation(libs.bundles.kotlin)
    implementation(libs.kotlinxSerializationJson)
    testImplementation(libs.awsSdkKotlinSqs)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testImplementation(libs.bundles.testcontainers)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
