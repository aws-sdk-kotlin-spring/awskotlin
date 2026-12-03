plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
}

base { archivesName.set("awskotlin-core") }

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
