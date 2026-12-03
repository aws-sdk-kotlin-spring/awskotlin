plugins {
    id("awskotlin.kotlin-library")
}


dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSecretManager)
    implementation(libs.bundles.kotlin)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
