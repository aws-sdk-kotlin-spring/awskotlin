plugins {
    id("awskotlin.kotlin-library")
}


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
