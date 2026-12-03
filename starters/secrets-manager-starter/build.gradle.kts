plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
}

base { archivesName.set("awskotlin-secrets-manager-spring-boot-starter") }

dependencies {
    api(project(":secrets-manager"))
    api(project(":core"))
    implementation(libs.bundles.spring)
    implementation(libs.bundles.kotlin)
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
