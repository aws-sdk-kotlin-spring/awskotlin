plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.dependencyManagement)
    `java-library`
}

group = "io.github.awskotlin"

base { archivesName.set("awskotlin-sqs-spring-boot-starter") }

repositories { mavenCentral() }

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:${libs.versions.springboot.get()}")
    }
}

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

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

tasks.withType<Test> { useJUnitPlatform() }
