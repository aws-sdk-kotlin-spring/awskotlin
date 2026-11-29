package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.createQueue
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName

/**
 * Accumulating options for a queue creation created by [QueueOperations.create].
 * Options are chained methods; the suspend terminal [send] creates the queue and
 * maps the response to a [CreateQueueResult].
 *
 * The queue selector is used as the queue name. Creation is idempotent when the queue
 * already exists with identical attributes. SDK errors are mapped to typed template
 * errors with the original cause preserved.
 */
class CreateQueueSpec internal constructor(private val client: SqsClient, private val queueName: String,) {
    private var attributes: Map<QueueAttributeName, String>? = null
    private var tags: Map<String, String>? = null

    /** Sets queue attributes sent with the create request (for example `VisibilityTimeout`). */
    fun attributes(attributes: Map<QueueAttributeName, String>): CreateQueueSpec = apply {
        this.attributes = attributes
    }

    /** Sets tags applied to the queue on creation. */
    fun tags(tags: Map<String, String>): CreateQueueSpec = apply { this.tags = tags }

    /** Creates the queue with the configured options. */
    suspend fun send(): CreateQueueResult {
        val response = mapSqsSdkErrors(queueName, "create queue") {
            client.createQueue {
                queueName = this@CreateQueueSpec.queueName
                this@CreateQueueSpec.attributes?.let { this.attributes = it }
                this@CreateQueueSpec.tags?.let { this.tags = it }
            }
        }
        return CreateQueueResult(
            queueUrl =
            response.queueUrl
                ?: throw SqsOperationException("CreateQueue returned no queue URL for $queueName")
        )
    }
}
