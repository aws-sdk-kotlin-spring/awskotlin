import com.adarshr.gradle.testlogger.TestLoggerExtension
import com.adarshr.gradle.testlogger.theme.ThemeType
import io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension
import org.gradle.api.logging.LogLevel
import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.testing.Test
import org.gradle.plugins.signing.SigningExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jmailen.gradle.kotlinter.KotlinterExtension

plugins {
    alias(libs.plugins.springBoot) apply false
    alias(libs.plugins.dependencyManagement) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinPluginSpring) apply false
    alias(libs.plugins.kotlinPluginSerialization) apply false
    alias(libs.plugins.kotlinter) apply false
    alias(libs.plugins.testLogger) apply false
}

subprojects {
    group = "io.github.awskotlin"
    repositories { mavenCentral() }

    // Shared Kotlin JVM defaults: Spring BOM, toolchain, tests, kotlinter.
    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        apply(plugin = "io.spring.dependency-management")

        extensions.configure<DependencyManagementExtension>("dependencyManagement") {
            imports {
                mavenBom("org.springframework.boot:spring-boot-dependencies:${libs.versions.springboot.get()}")
            }
        }

        extensions.configure<KotlinJvmProjectExtension>("kotlin") {
            jvmToolchain(libs.versions.java.get().toInt())
        }

        tasks.withType<Test>().configureEach { useJUnitPlatform() }

        apply(plugin = "org.jmailen.kotlinter")

        extensions.configure<KotlinterExtension>("kotlinter") {
            ignoreLintFailures = false
            ignoreFormatFailures = true
            reporters = arrayOf("checkstyle", "plain")
        }

        // ktlint 1.8.0 (bundled by kotlinter) needs kotlin-compiler-embeddable 2.2.x;
        // pin lint classpath only — compilation still uses the catalog Kotlin version.
        // Register the rule in afterEvaluate so it runs after Kotlin/Spring version alignment.
        afterEvaluate {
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
                        because("ktlint 1.8.0 is not compatible with kotlin-compiler-embeddable 2.4.x")
                    }
                }
            }
        }
    }

    plugins.withId("java-library") {
        apply(plugin = "maven-publish")
        apply(plugin = "signing")
        apply(plugin = "com.adarshr.test-logger")

        extensions.configure<TestLoggerExtension>("testlogger") {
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

        extensions.configure<JavaPluginExtension> {
            withSourcesJar()
        }

        // Central requires a javadoc artifact; KDoc is not javadoc, so ship an empty jar.
        val javadocJar = tasks.register<Jar>("javadocJar") {
            archiveClassifier.set("javadoc")
        }

        // archivesName is set in each module's build script body, so read it after evaluation.
        afterEvaluate {
            extensions.configure<PublishingExtension> {
                publications {
                    create<MavenPublication>("maven") {
                        from(components["java"])
                        artifact(javadocJar)
                        artifactId = extensions.getByType<BasePluginExtension>().archivesName.get()
                        pom {
                            name.set(artifactId)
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

            extensions.configure<SigningExtension> {
                val signingKey = System.getenv("SIGNING_KEY")
                if (signingKey != null) {
                    useInMemoryPgpKeys(signingKey, System.getenv("SIGNING_PASSWORD"))
                    sign(extensions.getByType<PublishingExtension>().publications["maven"])
                }
            }
        }
    }
}
