plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
}

base { archivesName.set("awskotlin-s3") }

dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinS3)
    implementation(libs.bundles.kotlin)
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testImplementation(libs.bundles.testcontainers)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
