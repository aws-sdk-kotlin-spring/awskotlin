plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.dependencyManagement)
    alias(libs.plugins.kotlinter)
    `java-library`
}

group = "io.github.awskotlin"

base { archivesName.set("awskotlin-common") }

repositories { mavenCentral() }

dependencies {
    implementation(libs.kotlinStdlib)
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }
