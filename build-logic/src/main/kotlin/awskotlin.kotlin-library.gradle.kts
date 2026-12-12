import com.adarshr.gradle.testlogger.theme.ThemeType
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.logging.LogLevel
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.testing.Test

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-library`
    id("io.spring.dependency-management")
    id("org.jmailen.kotlinter")
    id("com.adarshr.test-logger")
    `maven-publish`
    signing
}

group = "io.github.awskotlin"

base {
    // Starters: :starters:s3-starter -> awskotlin-s3-spring-boot-starter
    archivesName.convention(
        if (path.startsWith(":starters:")) {
            "awskotlin-${name.removeSuffix("-starter")}-spring-boot-starter"
        } else {
            "awskotlin-$name"
        },
    )
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
val springBootVersion = libs.findVersion("springboot").get().requiredVersion
val kotlinVersion = libs.findVersion("kotlin").get().requiredVersion
val javaVersion = libs.findVersion("java").get().requiredVersion.toInt()

dependencyManagement {
    imports {
        // Spring Boot 4.2 pins kotlin.version to 2.4.21, including kotlin-compiler-embeddable.
        // Kotlin 2.5's build-tools implementation requires ClassLoadersCache from the 2.5.0 compiler jar.
        mavenBom("org.springframework.boot:spring-boot-dependencies:$springBootVersion") {
            bomProperty("kotlin.version", kotlinVersion)
        }
    }
}

kotlin {
    jvmToolchain(javaVersion)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

kotlinter {
    ignoreLintFailures = false
    ignoreFormatFailures = true
    reporters = arrayOf("checkstyle", "plain")
}

testlogger {
    theme = ThemeType.MOCHA
    showExceptions = true
    showStackTraces = true
    showFullStackTraces = false
    showCauses = true
    slowThreshold = 2000
    showSummary = true
    showPassed = true
    showSkipped = true
    showFailed = true
    showStandardStreams = false
    logLevel = LogLevel.LIFECYCLE
}

java {
    withSourcesJar()
}

// Central requires a javadoc artifact; KDoc is not javadoc, so ship an empty jar.
val javadocJar =
    tasks.register<Jar>("javadocJar") {
        archiveClassifier.set("javadoc")
    }

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifact(javadocJar)
            pom {
                description.set("AWS SDK for Kotlin integration with Spring Boot (${project.name})")
                url.set("https://github.com/aws-sdk-kotlin-spring/awskotlin")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        id.set("hantsy")
                        name.set("hantsy")
                    }
                }
                scm {
                    connection.set("scm:git:https://github.com/aws-sdk-kotlin-spring/awskotlin.git")
                    developerConnection.set("scm:git:ssh://git@github.com/aws-sdk-kotlin-spring/awskotlin.git")
                    url.set("https://github.com/aws-sdk-kotlin-spring/awskotlin")
                }
            }
        }
    }
    repositories {
        maven {
            name = "github-awskotlin-spring"
            url = uri("https://maven.pkg.github.com/aws-sdk-kotlin-spring/awskotlin")
            credentials {
                username = (findProperty("gpr.user") as String?) ?: System.getenv("GITHUB_ACTOR")
                password = (findProperty("gpr.key") as String?) ?: System.getenv("GITHUB_TOKEN")
            }
        }
        // -Pcentral stages signed artifacts locally for upload to the Sonatype Central Portal.
        if (hasProperty("central")) {
            maven {
                name = "CentralStaging"
                url = uri(layout.buildDirectory.dir("staging-deploy"))
            }
        }
    }
}

afterEvaluate {
    // ktlint 1.8.0 needs kotlin-compiler-embeddable 2.2.x; pin after Kotlin/Spring alignment.
    configurations.named("ktlint") {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin" &&
                requested.name in
                setOf(
                    "kotlin-compiler-embeddable",
                    "kotlin-daemon-embeddable",
                    "kotlin-script-runtime",
                    "kotlin-build-tools-api",
                )
            ) {
                useVersion("2.2.21")
                because("ktlint 1.8.0 is not compatible with kotlin-compiler-embeddable 2.4+")
            }
        }
    }

    publishing.publications.named<MavenPublication>("maven") {
        artifactId = base.archivesName.get()
        pom.name.set(artifactId)
    }

    val signingKey = System.getenv("SIGNING_KEY")
    if (signingKey != null) {
        signing {
            useInMemoryPgpKeys(signingKey, System.getenv("SIGNING_PASSWORD"))
            sign(publishing.publications["maven"])
        }
    }
}
