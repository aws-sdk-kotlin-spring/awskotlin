package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient

/**
 * Entry point for fluent SQS operations backed by the AWS SDK for Kotlin [SqsClient].
 *
 * Obtain queue-scoped operations with [queue]; the queue name or URL is
 * resolved lazily on the first operation. Create queues with [createQueue].
 */
class SqsTemplate(
    private val client: SqsClient,
    private val converter: SqsMessageConverter = KotlinxSqsMessageConverter(),
    private val queueResolver: SqsQueueResolver = SqsQueueResolver(client),
) {
    /** Returns operations scoped to [queueNameOrUrl]. No request is made. */
    fun queue(queueNameOrUrl: String): QueueOperations =
        QueueOperations(client, converter, queueResolver, queueNameOrUrl)

    /**
     * Creates a queue named [queueName]; options are set with the option methods in the
     * optional trailing [configure] lambda ([CreateQueueSpec] receiver). A direct suspend
     * terminal that returns the create result with the queue URL. Creation is idempotent
     * when the queue already exists with identical attributes.
     */
    suspend fun createQueue(queueName: String, configure: CreateQueueSpec.() -> Unit = {},): CreateQueueResult =
        CreateQueueSpec(client, queueName).apply(configure).execute()
}
