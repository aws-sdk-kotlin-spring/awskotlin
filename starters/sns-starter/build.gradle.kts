plugins {
    id("awskotlin.kotlin-library")
}


dependencies {
    api(project(":sns"))
    api(project(":core"))
    compileOnly(project(":sqs"))
    implementation(libs.bundles.spring)
    implementation(libs.bundles.kotlin)
    testImplementation(project(":sqs"))
    testImplementation(libs.bundles.springtest)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
