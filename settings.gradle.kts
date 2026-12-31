pluginManagement {
    includeBuild("build-logic")
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    // Apply the foojay-resolver plugin to allow automatic download of JDKs
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
    }
}

rootProject.name = "awskotlin"
include("core")
include("s3")
include("secrets-manager")
include("sns")
include("sns-sqs-fanout")
include("sqs")
include("starters:s3-starter")
include("starters:secrets-manager-starter")
include("starters:sns-starter")
include("starters:sqs-starter")
