# awskotlin

[![Build](https://github.com/aws-sdk-kotlin-spring/awskotlin/actions/workflows/build.yml/badge.svg)](https://github.com/aws-sdk-kotlin-spring/awskotlin/actions/workflows/build.yml)

AWS SDK for Kotlin integration with Spring Boot: fluent, coroutine-friendly templates and Spring Boot starters for S3, Secrets Manager, SQS, and SNS.

## Modules

- `awskotlin-core`: shared auto-configuration, `awskotlin.*` configuration properties, and credentials provider support.
- `awskotlin-model`: shared `Message`, `Header`, and message converters used by SQS and SNS.
- `awskotlin-s3`: `S3Template` with bucket- and object-scoped operations.
- `awskotlin-secrets-manager`: `SecretsManagerTemplate` for secret retrieval.
- `awskotlin-sqs`: `SqsTemplate`, `@SqsListener` annotation-driven listeners, and a kotlinx.serialization message converter.
- `awskotlin-sns`: `SnsTemplate` and SNS notification parsing (including SNS→SQS fan-out).
- `awskotlin-{s3,secrets-manager,sqs,sns}-spring-boot-starter`: Spring Boot auto-configuration for each service.

## Usage

Add a starter (snapshots are published to GitHub Packages on every push to `main`):

```kotlin
repositories {
    mavenCentral()
    maven {
        name = "github-awskotlin-spring"
        url = uri("https://maven.pkg.github.com/aws-sdk-kotlin-spring/*")
        mavenContent { snapshotsOnly() }
        credentials {
            username = (findProperty("gpr.user") as String?) ?: System.getenv("GITHUB_ACTOR")
            password = (findProperty("gpr.key") as String?) ?: System.getenv("GITHUB_TOKEN")
        }
    }
}

dependencies {
    implementation("io.github.awskotlin:awskotlin-sqs-spring-boot-starter:0.1.0-SNAPSHOT")
}
```

Configure the region (and optional static credentials) under the `awskotlin` prefix:

```properties
awskotlin.region=us-east-1
```

Send and receive messages with the auto-configured `SqsTemplate`:

```kotlin
@Service
class OrderMessaging(private val sqs: SqsTemplate) {
    suspend fun send(event: OrderEvent) = sqs.queue("orders").send(event)
}

@Component
class OrderListener {
    @SqsListener("orders")
    suspend fun onMessage(message: String) {
        // handle the payload; the message is deleted on successful return
    }
}
```

S3 works the same way with `S3Template` — scope to a bucket and key, then a direct suspend verb:

```kotlin
s3.bucket("my-bucket").key("hello.txt").put("Hello", "text/plain")
val bytes: ByteArray? = s3.bucket("my-bucket").key("hello.txt").bytes()
```

See the [examples](https://github.com/aws-sdk-kotlin-spring/examples) repository for a runnable Spring Boot application.

## Stack

| Component | Version |
| --- | --- |
| Spring Boot | 4.2.0 |
| Kotlin | 2.5.0 |
| AWS SDK for Kotlin | 1.9.54 (`aws.sdk.kotlin:bom`) |
| Java | 21 |
| Gradle | 9.9.3 |

## Building

```bash
./gradlew build
```

LocalStack integration tests require Docker and a `LOCALSTACK_AUTH_TOKEN` (LocalStack 4 license); they are skipped when the token is absent.

## Publishing

- Every push to `main` publishes `0.1.0-SNAPSHOT` artifacts to [GitHub Packages](https://github.com/orgs/aws-sdk-kotlin-spring/packages).
- Maven Central releases run through the manual `Publish to Maven Central` workflow (`-Pcentral` stages signed artifacts for the Sonatype Central Portal).

## Contributing

Contributions are welcome — issues, pull requests, and feature suggestions are all encouraged.