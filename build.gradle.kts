import org.gradle.api.plugins.BasePluginExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.tasks.bundling.Jar
import org.gradle.plugins.signing.SigningExtension

plugins {
    alias(libs.plugins.springBoot) apply false
    alias(libs.plugins.dependencyManagement) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinPluginSpring) apply false
    alias(libs.plugins.kotlinter) apply false
    alias(libs.plugins.testLogger) apply false
}

subprojects {
    plugins.withId("java-library") {
        apply(plugin = "maven-publish")
        apply(plugin = "signing")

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