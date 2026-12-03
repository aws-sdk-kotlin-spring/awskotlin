plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.dependencyManagement)
    `java-library`
}

group = "io.github.awskotlin"

base { archivesName.set("awskotlin-secrets-manager") }

repositories { mavenCentral() }

dependencyManagement {
    imports {
        mavenBom("org.springframework.boot:spring-boot-dependencies:${libs.versions.springboot.get()}")
    }
}

dependencies {
    api(platform(libs.awsSdkKotlinBom))
    api(libs.awsSdkKotlinSecretManager)
    implementation(libs.bundles.kotlin)
    testImplementation(libs.bundles.kotlintest)
    testImplementation(libs.bundles.mockk)
    testRuntimeOnly(libs.junitPlatformLauncher)
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

tasks.withType<Test> { useJUnitPlatform() }