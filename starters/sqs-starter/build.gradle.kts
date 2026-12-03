plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
}

base { archivesName.set("awskotlin-sqs-spring-boot-starter") }

dependencies {
    api(project(":sqs"))
    api(project(":core"))
    implementation(libs.bundles.spring)
    implementation(libs.bundles.kotlin)
    compileOnly(libs.bundles.jackson)
    testImplementation(libs.bundles.jackson)
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testImplementation(libs.bundles.testcontainers)
    testImplementation(libs.bundles.awaitility)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
