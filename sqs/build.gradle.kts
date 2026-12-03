plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinPluginSerialization)
    `java-library`
}

base { archivesName.set("awskotlin-sqs") }

dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSqs)
    implementation(libs.bundles.kotlin)
    implementation(libs.bundles.spring)
    implementation(libs.kotlinReflect)
    implementation(libs.kotlinxSerializationJson)
    compileOnly(libs.bundles.jackson)
    testImplementation(libs.bundles.jackson)
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
