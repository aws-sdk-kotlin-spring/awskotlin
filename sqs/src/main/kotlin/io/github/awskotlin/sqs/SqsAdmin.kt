package io.github.awskotlin.sqs

/**
 * Administrative SQS operations (create / exists queue).
 *
 * Prefer CLI / console / IaC in production. Obtained via [SqsTemplate.admin].
 * Runtime send/receive stay on [SqsTemplate.queue].
 *
 * Spring Cloud AWS does **not** put create-queue on `SqsTemplate`; missing queues are
 * optionally created by the listener via `QueueNotFoundStrategy.CREATE`. Explicit admin
 * create/exists live here instead.
 */
class SqsAdmin internal constructor(
    private val client: aws.sdk.kotlin.services.sqs.SqsClient,
    private val queueResolver: SqsQueueResolver
) {
    /** Returns admin operations for [queueNameOrUrl]. No request is made. */
    fun queue(queueNameOrUrl: String): QueueAdminOperations =
        QueueAdminOperations(client, queueResolver, queueNameOrUrl)
}

/**
 * Queue-scoped admin operations: create and exists.
 */
class QueueAdminOperations internal constructor(
    private val client: aws.sdk.kotlin.services.sqs.SqsClient,
    private val queueResolver: SqsQueueResolver,
    private val queueNameOrUrl: String
) {
    /**
     * Creates this queue; options via [configure] ([CreateQueueSpec]). Idempotent when the
     * queue already exists with identical attributes. The selector is used as the queue name.
     */
    suspend fun create(configure: CreateQueueSpec.() -> Unit = {}): CreateQueueResult =
        CreateQueueSpec(client, queueNameOrUrl).apply(configure).execute()

    /**
     * Returns `true` when the queue exists.
     * [SqsClientException.Code.NOT_FOUND] maps to `false`; other mapped failures propagate.
     */
    suspend fun exists(): Boolean = try {
        queueResolver.resolve(queueNameOrUrl)
        true
    } catch (e: SqsClientException) {
        if (e.code == SqsClientException.Code.NOT_FOUND) false else throw e
    }
}
