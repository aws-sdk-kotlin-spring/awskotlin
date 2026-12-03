plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.dependencyManagement)
    `java-library`
}

group = "io.github.awskotlin"

base { archivesName.set("awskotlin-secrets-manager-spring-boot-starter") }

repositories { mavenCentral() }

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:${libs.versions.springboot.get()}")
    }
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

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

tasks.withType<Test> { useJUnitPlatform() }