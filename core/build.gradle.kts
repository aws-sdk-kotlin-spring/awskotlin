plugins {
    id("awskotlin.kotlin-library")
}


dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinHttp)
    // aws-http does not transitively expose aws-config, which contains the credentials providers.
    api(libs.awsSdkKotlinConfig)
    implementation(libs.bundles.spring)
    implementation(libs.bundles.kotlin)
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
