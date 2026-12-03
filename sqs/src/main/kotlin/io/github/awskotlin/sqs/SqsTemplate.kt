package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.deleteQueue
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

/**
 * Entry point for fluent SQS operations backed by the AWS SDK for Kotlin [SqsClient].
 *
 * Runtime send / receive / ack: [queue].
 * Administrative queue ops (prefer CLI / console / IaC in production): [createQueue],
 * [queueExists], [deleteQueue]. Spring Cloud AWS keeps create off `SqsTemplate` (listener
 * `QueueNotFoundStrategy.CREATE`); this library exposes explicit admin methods instead.
 */
class SqsTemplate(
    private val client: SqsClient,
    private val converter: SqsMessageConverter = KotlinxSqsMessageConverter(),
    private val queueResolver: SqsQueueResolver = SqsQueueResolver(client)
) {
    /** Returns runtime operations scoped to [queueNameOrUrl]. No request is made. */
    fun queue(queueNameOrUrl: String): QueueOperations =
        QueueOperations(client, converter, queueResolver, queueNameOrUrl)

    /**
     * Creates a queue named [queueName]; options via [configure] ([CreateQueueSpec]).
     * Idempotent when the queue already exists with identical attributes.
     */
    suspend fun createQueue(queueName: String, configure: CreateQueueSpec.() -> Unit = {}): CreateQueueResult =
        CreateQueueSpec(client, queueName).apply(configure).execute()

    /**
     * Returns `true` when the queue identified by [queueNameOrUrl] exists.
     * [SqsClientException.Code.NOT_FOUND] maps to `false`; other mapped failures propagate.
     */
    suspend fun queueExists(queueNameOrUrl: String): Boolean = try {
        queueResolver.resolve(queueNameOrUrl)
        true
    } catch (e: SqsClientException) {
        if (e.code == SqsClientException.Code.NOT_FOUND) false else throw e
    }

    /**
     * Deletes the queue identified by [queueNameOrUrl].
     * Modeled [QueueDoesNotExist] becomes [SqsClientException.Code.NOT_FOUND]; other SDK
     * failures become [SqsClientException.Code.OPERATION]. The resolver cache is invalidated
     * after a successful delete and on not-found.
     */
    suspend fun deleteQueue(queueNameOrUrl: String) {
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        try {
            client.deleteQueue { this.queueUrl = queueUrl }
            queueResolver.invalidate(queueNameOrUrl)
        } catch (e: QueueDoesNotExist) {
            queueResolver.invalidate(queueNameOrUrl)
            throw SqsClientException(
                SqsClientException.Code.NOT_FOUND,
                "Queue not found: $queueNameOrUrl",
                e
            )
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to delete queue $queueNameOrUrl",
                e
            )
        }
    }
}
