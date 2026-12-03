plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.dependencyManagement)
    `java-library`
}

group = "io.github.awskotlin"

base { archivesName.set("awskotlin-sns") }

repositories { mavenCentral() }

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:${libs.versions.springboot.get()}")
    }
}

dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSns)
    api(libs.awsSdkKotlinSqs)
    implementation(libs.bundles.kotlin)
    implementation(libs.kotlinxSerializationJson)
    testImplementation(libs.awsSdkKotlinSqs)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testImplementation(libs.bundles.testcontainers)
    testRuntimeOnly(libs.junitPlatformLauncher)
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

tasks.withType<Test> { useJUnitPlatform() }