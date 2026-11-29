# Fluent Template API — Design Doc

Status: accepted (2026-11-29) · Version stays 0.1.0-SNAPSHOT (active development)

Makes the `XxxTemplate` APIs uniformly fluent in the style of Spring's `JdbcClient` and
Spring AMQP 3.3 / Rabbit 4.2 `AmqpClient`:

> scope → factory → chained options → outcome-shaped suspend terminal

This replaces the current mix of property-assignment lambdas (`send(msg) { delay = ... }`),
backtick-escaped accessors (`` bucket.`object`(key) ``), and raw SDK `*Response` return types.

## 1. Goals

1. **One style, one rule.** Single-outcome operations (all writes) are direct suspend
   terminals that take a trailing configuration lambda; multi-outcome operations (reads)
   are specs with outcome-shaped terminals. A reader can predict the shape of any
   operation without looking it up.
2. **Mapped results.** Terminals never return raw SDK `*Response` types. They return small
   result data classes (or single values) containing what the operation actually produces —
   no `!!`, no `?: throw`, no `.secretString` digging.
3. **Zero ceremony for the common case.** Zero-option operations are direct suspend
   terminals; payload ergonomics remove `ByteStream` construction from user code.
4. **The raw client is the escape hatch.** Every starter keeps exposing its configured
   `XxxClient` bean. Anything the template does not map is done with the client directly —
   there are no `raw`-suffixed methods.

## 2. API laws

These apply to every template; deviations are bugs.

| # | Law | Meaning |
|---|-----|---------|
| L1 | **Scoped accessors** | Templates hand out scoped operations (`bucket()`, `queue()`, `topic()`, `secret()`). Selectors resolve lazily on the first terminal; no request is made at scoping time. |
| L2 | **One outcome → direct terminal** | An operation with a single outcome is a suspend terminal carrying its payload. Required and commonly-used options are direct parameters of the terminal (`publish(message, subject)`, `send(payload, delay)`, `subscribe(protocol, endpoint, rawMessageDelivery)`); the trailing configuration lambda carries the long tail of rarely-used options (`queue.send(event, 30.seconds) { messageAttributes(attrs) }`). Nothing is lazy: the terminal performs the request. This mirrors Spring's `JmsClient` and the AWS SDK for Kotlin DSL. |
| L3 | **Several outcomes → spec** | Only multi-outcome reads keep the spec shape: the factory returns a spec, options chain fluently (`fun x(v: T): Spec = apply { ... }`), and outcome-shaped terminals perform the request. |
| L4 | **Outcome-shaped terminals** | Terminals are named for the outcome: `.bytes()` / `.string()` / `.single()` / `.singleOrNull()` / `.list()` / `.page()` for reads. Cold streams are the exception: `.flow()` returns a `Flow` that performs requests per poll on collection. No `build()`, no generic `execute()`. |
| L5 | **One option vocabulary** | The same option methods exist in both shapes: called inside a write's trailing lambda or chained on a read's spec (`delay(30.seconds)` vs `.timeout(10.seconds)`). Configuration receivers mutate and return `Unit`; specs return themselves. No property assignment anywhere. |
| L6 | **Mapped results** | Terminals never return SDK `*Response` types. Top-level responses map to small result data classes or single values; nested SDK model types (`MessageAttributeValue`, S3 `S3Object` summaries, …) are reused as-is when they are already plain data carriers. Responses whose only payload is unused metadata map to `Unit`. |
| L7 | **Honest nullability** | Result fields are nullable exactly as the SDK models them, with one exception: when a field is the operation's *raison d'être* (`queueUrl`, `topicArn`, `subscriptionArn`, secret `arn`/`name`) and AWS always returns it on success, the result makes it non-null and the template throws its typed exception if the SDK returns null (SDK anomaly). |
| L8 | **Errors stay typed and local** | SQS keeps its typed exception mapping and extends it to all operations. S3, SNS and Secrets Manager propagate SDK exceptions unchanged, except `exists()`-style checks, which map the modeled `NotFound` to `false`. Partial failures (batch deletes) are returned, not thrown. |
| L9 | **SDK DSL familiarity** | The templates remain a simplification of the AWS SDK for Kotlin, not an abstraction over a messaging framework. No Spring Integration, no `spring-messaging` `Message<T>` — unlike spring-cloud-aws. |

### Anatomy of a call

```kotlin
val queue = sqs.queue("orders")        // L1: scope — no request

queue.send(OrderEvent("a1", 42)) {     // L2: direct suspend terminal with a trailing configuration lambda
    delay(30.seconds)                  // L5: option method on the configuration receiver
}

queue.receive<OrderEvent>()            // L3: factory — no request (multi-outcome read)
    .timeout(10.seconds)               // L5: option method on the spec
    .acknowledgement(SqsAcknowledgementMode.MANUAL)
    .singleOrNull()                    // L4: suspend terminal — the only step that performs a request
```

## 3. Target API

### 3.1 S3 (`awskotlin-s3`)

```kotlin
class S3Template(private val client: S3Client) {
    fun bucket(bucket: String): BucketOperations
}

class BucketOperations internal constructor(client, bucket) {
    fun objectAt(key: String): ObjectOperations
    suspend fun exists(): Boolean
    suspend fun create(locationConstraint: BucketLocationConstraint? = null): Unit
    fun listObjects(prefix: String? = null): ListObjectsSpec
    suspend fun deleteObjects(keys: List<String>): DeleteObjectsResult
}

class ObjectOperations internal constructor(client, bucket, key) {
    suspend fun put(body: String, contentType: String? = null, configure: PutObjectSpec.() -> Unit = {}): PutObjectResult
    suspend fun put(body: ByteArray, contentType: String? = null, configure: PutObjectSpec.() -> Unit = {}): PutObjectResult
    suspend fun put(body: Path, contentType: String? = null, configure: PutObjectSpec.() -> Unit = {}): PutObjectResult
    suspend fun put(body: ByteStream, contentType: String? = null, configure: PutObjectSpec.() -> Unit = {}): PutObjectResult
    fun get(range: String? = null): GetObjectSpec
    suspend fun copyTo(destinationKey: String, configure: CopyObjectSpec.() -> Unit = {}): CopyObjectResult
    suspend fun delete(): Unit
    suspend fun exists(): Boolean
    suspend fun presignGet(duration: Duration = 15.minutes): Url
}

class PutObjectSpec {
    fun metadata(values: Map<String, String>)
    fun storageClass(storageClass: StorageClass)
}

class GetObjectSpec {
    fun versionId(versionId: String): GetObjectSpec
    suspend fun bytes(): ByteArray?
    suspend fun string(): String?
}

class CopyObjectSpec {
    fun storageClass(storageClass: StorageClass)
    fun metadata(values: Map<String, String>)
}

class ListObjectsSpec {
    fun maxKeys(maxKeys: Int): ListObjectsSpec
    fun delimiter(delimiter: String): ListObjectsSpec
    fun continuationToken(token: String): ListObjectsSpec
    fun startAfter(key: String): ListObjectsSpec
    suspend fun page(): S3Page
    fun flow(): Flow<aws.sdk.kotlin.services.s3.model.S3Object>   // follows NextContinuationToken
}

data class S3Page(
    val contents: List<aws.sdk.kotlin.services.s3.model.S3Object>,
    val commonPrefixes: List<String>,
    val nextContinuationToken: String?,
    val keyCount: Int?,
)
```

Notes:

- `` `object` `` becomes `objectAt` — no backtick escaping at call sites.
- `put` overloads accept `String` / `ByteArray` / `Path` / `ByteStream`; users never construct
  a `ByteStream` themselves. `String` uploads are UTF-8.
- `bucket.create()` keeps its single positional `locationConstraint` (L5) and maps to `Unit`
  (the response carries only the legacy `location`; L6).
- `delete()` maps to `Unit`; versioned-bucket callers who need `versionId`/`deleteMarker`
  use the injected `S3Client` (escape hatch).
- `exists()` uses HeadObject and maps modeled `NotFound` to `false` (L8).
- `presignGet` uses the SDK presigner; the returned URL is ready for `GET`.
- `flow()` pages lazily: each poll requests the next page with the previous token and
  completes the flow after the final page.

Before → after:

```kotlin
// before
s3.bucket("b").`object`("k").put(ByteStream.fromString("Hello")) { contentType = "text/plain" }
s3.bucket("b").`object`("k").get().bytes()

// after
s3.bucket("b").objectAt("k").put("Hello", "text/plain")
s3.bucket("b").objectAt("k").get().bytes()
```

### 3.2 SQS (`awskotlin-sqs`)

```kotlin
class SqsTemplate(
    private val client: SqsClient,
    private val converter: SqsMessageConverter = KotlinxSqsMessageConverter(),
    private val queueResolver: SqsQueueResolver = SqsQueueResolver(client),
) {
    fun queue(queueNameOrUrl: String): QueueOperations
    suspend fun createQueue(queueName: String, configure: CreateQueueSpec.() -> Unit = {}): CreateQueueResult
}

class QueueOperations internal constructor(client, converter, queueResolver, queueNameOrUrl) {
    suspend fun send(payload: Any, delay: Duration? = null, configure: SendSpec.() -> Unit = {}): SendResult
    fun <T : Any> receive(targetType: Class<T>): ReceiveSpec<T>   // + reified extension receive<T>()
    suspend fun url(): String
    suspend fun exists(): Boolean
    suspend fun acknowledge(message: SqsMessage<*>): Unit
    suspend fun acknowledge(messages: List<SqsMessage<*>>): Unit
    suspend fun reject(message: SqsMessage<*>): Unit
}

class SendSpec {
    fun messageAttributes(values: Map<String, MessageAttributeValue>)
    fun messageGroupId(groupId: String)
    fun messageDeduplicationId(dedupId: String)
}

data class SendResult(val messageId: String?, val sequenceNumber: String?)

class CreateQueueSpec {
    fun attributes(values: Map<QueueAttributeName, String>)
    fun tags(values: Map<String, String>)
}

class ReceiveSpec<T : Any> {
    fun timeout(duration: Duration): ReceiveSpec<T>               // default 10 s, clamped 0..20 (L8 on negative)
    fun acknowledgement(mode: SqsAcknowledgementMode): ReceiveSpec<T>
    fun maxMessages(count: Int): ReceiveSpec<T>                   // default 10, 1..10
    fun visibilityTimeout(duration: Duration): ReceiveSpec<T>
    fun onConversionError(policy: ConversionErrorPolicy): ReceiveSpec<T>   // default FAIL
    suspend fun single(): SqsMessage<T>                           // NoSuchElementException when empty
    suspend fun singleOrNull(): SqsMessage<T>?
    suspend fun list(): List<SqsMessage<T>>
    fun flow(): Flow<SqsMessage<T>>                               // polls until an empty poll, then completes
}

enum class ConversionErrorPolicy {
    FAIL,   // throw SqsMessageConversionException (current behavior)
    SKIP,   // drop the message from results, never delete it, leave it in flight
}
```

Notes:

- `send(payload)` is the direct terminal; the commonly-used `delay` is a direct
  parameter (`send(event, 30.seconds)`), the remaining options ride in the trailing
  lambda — the JmsClient shape, with no lazy spec and no double verb.
- `createQueue(name)` lives on the template (mirroring `SnsTemplate.createTopic`), not on
  `QueueOperations`: creating a queue is not scoped to an existing queue.
- `onConversionError(SKIP)` fixes the main reported friction: the example service currently
  bypasses the template with a raw `SqsClient` + `runCatching` to skip bad bodies. With
  `SKIP`, conversion-failed messages are excluded and left in the queue (they become
  visible again after the visibility timeout). Poison-pill loops are the caller's choice;
  combine with `acknowledgement(MANUAL)` to inspect the raw `body`/`attributes` before
  deciding. In `AUTO` mode a `SKIP`ped message is never deleted.
- `flow()` is the cold-stream exception to L4: collection performs polls (up to
  `maxMessages` per poll) until an empty poll completes the flow.
- `acknowledge(messages)` uses DeleteMessageBatch and throws `SqsOperationException`
  naming the failed ids when any entry fails.
- `url()` returns the resolved queue URL (non-null, L7) and `exists()` maps
  `QueueDoesNotExist` to `false`.
- Batch *send* is deferred to Phase 2 (needs per-entry id/failure-policy design).

Before → after:

```kotlin
// before
sqs.queue("orders").send(event) { delay = 30.seconds }
val batch = sqs.queue("orders").receive<OrderEvent> { maxMessages = 5 }.list()

// after
sqs.queue("orders").send(event, 30.seconds)
val batch = sqs.queue("orders").receive<OrderEvent>().maxMessages(5).list()
```

### 3.3 SNS (`awskotlin-sns`)

```kotlin
class SnsTemplate(private val client: SnsClient, private val topicResolver: SnsTopicResolver) {
    fun topic(topicNameOrArn: String): TopicOperations
    suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit = {}): String
    suspend fun unsubscribe(subscriptionArn: String): Unit
}

class SnsTopicResolver {                       // lazy, mirror of SqsQueueResolver
    suspend fun resolve(nameOrArn: String): String   // ARN-shaped passes through; else ListTopics search;
}                                                    // throws SnsTopicNotFoundException

class TopicOperations internal constructor(client, topicResolver, topicNameOrArn) {
    suspend fun publish(message: String, subject: String? = null, configure: PublishSpec.() -> Unit = {}): PublishResult
    suspend fun subscribe(protocol: String, endpoint: String, rawMessageDelivery: Boolean? = null, configure: SubscribeSpec.() -> Unit = {}): String
    suspend fun delete(): Unit
}

class PublishSpec {
    fun messageStructure(structure: String)
    fun messageAttributes(values: Map<String, MessageAttributeValue>)
}

class SubscribeSpec {
    fun attributes(values: Map<String, String>)
    fun returnSubscriptionArn(returnArn: Boolean)
}

class CreateTopicSpec {
    fun attributes(values: Map<String, String>)
}
```

Notes:

- `topic()` accepts a name or ARN — closing the current inconsistency where SQS accepts
  name-or-URL but SNS is ARN-only. Resolution is lazy, like the SQS queue resolver.
- `createTopic(name)` returns the ARN directly. `publish(message, subject)` returns the
  message id; `subscribe(protocol, endpoint, rawMessageDelivery)` returns the subscription
  ARN — commonly-used options are direct parameters, the rest ride in the trailing lambda.
- `rawMessageDelivery` keeps its two-request behavior (subscribe, then
  SetSubscriptionAttributes) and still throws `IllegalStateException` when the subscribe
  response carries no ARN.

Before → after:

```kotlin
// before
val topicArn = sns.createTopic("order-events").topicArn ?: throw ...
sns.topic("arn:aws:sns:...").publish("hello") { subject = "New order" }

// after
val topicArn = sns.createTopic("order-events")
sns.topic("order-events").publish("hello", "New order")
```

### 3.4 Secrets Manager (`awskotlin-secrets-manager`)

```kotlin
class SecretsManagerTemplate(private val client: SecretsManagerClient) {
    fun secret(secretId: String): SecretOperations
}

class SecretOperations internal constructor(client, secretId) {
    fun get(): GetSecretSpec
    suspend fun create(secretValue: String, description: String? = null, configure: CreateSecretSpec.() -> Unit = {}): CreateSecretResult
    suspend fun update(secretValue: String, description: String? = null, configure: UpdateSecretSpec.() -> Unit = {}): UpdateSecretResult
    suspend fun delete(forceDeleteWithoutRecovery: Boolean = false, configure: DeleteSecretSpec.() -> Unit = {}): DeleteSecretResult
}

class GetSecretSpec {
    fun versionId(versionId: String): GetSecretSpec
    fun versionStage(stage: String): GetSecretSpec
    suspend fun string(): String?      // secretString; null for binary secrets or absent value
    suspend fun bytes(): ByteArray?    // secretBinary; null for string secrets
}

class CreateSecretSpec {
    fun kmsKeyId(keyId: String)
    fun forceOverwriteReplicaSecret(force: Boolean)
}

class UpdateSecretSpec {
    fun kmsKeyId(keyId: String)
}

class DeleteSecretSpec {
    fun recoveryWindowInDays(days: Int)
}
```

Before → after:

```kotlin
// before
secrets.secret("prod/payments/api-key").get().secretString
secrets.secret("x").update("new") { description = "rotated" }

// after
secrets.secret("prod/payments/api-key").get().string()
secrets.secret("x").update("new", "rotated")
```

## 4. Result type catalog

| Module | Type | Fields |
|--------|------|--------|
| s3 | `PutObjectResult` | `eTag: String?`, `versionId: String?` |
| s3 | `CopyObjectResult` | `lastModified: Instant?`, `eTag: String?`, `versionId: String?` |
| s3 | `S3Page` | `contents`, `commonPrefixes: List<String>`, `nextContinuationToken: String?`, `keyCount: Int?` |
| s3 | `DeleteObjectsResult` | `deleted: List<DeletedObject>`, `errors: List<DeleteObjectError>` (mapped from the SDK's `DeletedObject` / `Error` models) |
| sqs | `SendResult` | `messageId: String?`, `sequenceNumber: String?` |
| sqs | `CreateQueueResult` | `queueUrl: String` |
| sns | `PublishResult` | `messageId: String?`, `sequenceNumber: String?` |
| secrets | `CreateSecretResult` / `UpdateSecretResult` | `arn: String`, `name: String`, `versionId: String?` |
| secrets | `DeleteSecretResult` | `arn: String?`, `name: String?`, `deletionDate: Instant?` |

`Unit` is returned by: `bucket.create()`, `objectAt(k).delete()`, `topic.delete()`,
`unsubscribe()`, `queue.acknowledge()` / `queue.reject()`.

Nested SDK model types are reused as-is (L6): `StorageClass`, `MessageAttributeValue`,
`QueueAttributeName`, `S3Object` (SDK model, in `listObjects` results), and the maps that
carry them.

## 5. Error model

| Module | Behavior |
|--------|----------|
| sqs | All operations route through `mapSqsSdkErrors`: `QueueDoesNotExist` → `SqsQueueNotFoundException`; `ReceiptHandleIsInvalid` / `MessageNotInflight` / other `SqsException` → `SqsOperationException` (cause preserved). Validation (delay range, maxMessages, negative timeout) throws `SqsOperationException` at the terminal. Conversion failures: `SqsMessageConversionException`, governed by `ConversionErrorPolicy`. |
| sns | SDK exceptions propagate unchanged, plus `SnsTopicNotFoundException` when a name cannot be resolved to an ARN. |
| s3 | SDK exceptions propagate unchanged. `bucket.exists()` and `objectAt(k).exists()` map modeled `NotFound` to `false`. `DeleteObjectsResult.errors` carries partial failures instead of throwing. |
| secrets | SDK exceptions propagate unchanged (e.g. `ResourceNotFoundException`). |

## 6. Migration and rollout

- **Version**: stays 0.1.0-SNAPSHOT — active development, pre-1.0, so the break is clean — no
  deprecation shims, one release with release notes.
- **Order**: S3 first (showcase — most churn, all patterns appear), then SQS, SNS, Secrets Manager.
  Each module lands with its LocalStack integration tests updated.
- **Status**: ✅ S3, ✅ SQS, ✅ SNS, ✅ Secrets Manager — all four modules implemented (main + tests + examples + docs).
- **Listener infrastructure is untouched**: `@SqsListener`, `Acknowledge`, and the
  annotation registrar build on `QueueOperations`; only internal call sites adapt.
  `SnsSqsFanOut` initializer likewise.
- **Examples**: `SqsMessagingService` drops the raw-client workaround via
  `receive<T>().onConversionError(SKIP)`; `AwsNotificationService` loses `?: throw`;
  S3 example stores `String`/`ByteArray` directly.
- **Docs site**: rewrite the operation tables in `s3.md`, `sqs.md`, `sns.md`,
  `secrets-manager.md`; the selling points become "one chaining style, no `build()`, no
  property lambdas, mapped results".

## 7. Phase 2 backlog (not in 0.2.0)

- SQS: `sendBatch` with per-entry ids and a failure-handling policy; queue `attributes()`
  read/update; purge.
- SNS: `publishToPhoneNumber` (direct SMS); `listTopics()` / `listSubscriptions()` flows.
- S3: `presignPut`, `deleteBucket`, object tagging, `listBuckets()`, upload/download from
  `InputStream` / `Flow<ByteBuffer>` / Spring `Resource`, conditional copy options.
- Secrets Manager: `listSecrets()` flow, rotation functions (`rotateSecret`,
  `cancelRotateSecret`), `getRandomPassword`.
- Observability: Micrometer metrics/tracing for template calls (spring-cloud-aws ships
  observations; decide whether to adopt).
- Converter alignment: an SNS-side JSON converter so `publish()` can accept typed payloads
  like SQS does.

## 8. Open questions

1. **`objectAt` naming** — chosen over backticked `` `object` `` and over bucket-level
   `put(key, …)`/`get(key)`. Worth a final sanity check with users of the current API.
2. **Uniform `.send()` write terminal** — chosen for AMQPClient symmetry
   (`queue.create().send()` reads as "send a CreateQueue request"). Per-verb terminals
   (`.create()`, `.publish()`) were rejected because the factory already uses that verb.
3. **`S3Page` vs `ListObjectsResult`** — cosmetic; pick one in implementation.
4. **`flow()` completion semantics** — drain-until-empty chosen. Alternative: an
   infinite polling flow with a separate `take`-style control; rejected as surprising.
