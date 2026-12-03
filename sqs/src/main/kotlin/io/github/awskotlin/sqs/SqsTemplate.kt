package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient

/**
 * Entry point for fluent SQS operations backed by the AWS SDK for Kotlin [SqsClient].
 *
 * Runtime send / receive / ack: [queue].
 * Administrative create / exists queue: [admin].
 */
class SqsTemplate(
    private val client: SqsClient,
    private val converter: SqsMessageConverter = KotlinxSqsMessageConverter(),
    private val queueResolver: SqsQueueResolver = SqsQueueResolver(client)
) {
    /** Returns runtime operations scoped to [queueNameOrUrl]. No request is made. */
    fun queue(queueNameOrUrl: String): QueueOperations =
        QueueOperations(client, converter, queueResolver, queueNameOrUrl)

    /** Returns administrative queue operations (create / exists). */
    fun admin(): SqsAdmin = SqsAdmin(client, queueResolver)
}
