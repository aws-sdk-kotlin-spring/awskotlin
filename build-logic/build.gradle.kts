plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.springDependencyManagementPlugin)
    implementation(libs.kotlinterGradlePlugin)
    implementation(libs.testLoggerGradlePlugin)
}
