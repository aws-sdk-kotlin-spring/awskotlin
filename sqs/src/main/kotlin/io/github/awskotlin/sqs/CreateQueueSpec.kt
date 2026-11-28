package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.createQueue
import aws.sdk.kotlin.services.sqs.model.CreateQueueResponse
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName

/**
 * Configuration receiver for [QueueOperations.create]. Options are set as properties inside
 * the create configuration lambda; the internal terminal [execute] creates the queue and
 * returns its URL in [CreateQueueResponse.queueUrl].
 *
 * The queue selector is used as the queue name. Creation is idempotent when the queue
 * already exists with identical attributes. SDK errors are mapped to typed template errors
 * with the original cause preserved.
 */
class CreateQueueSpec internal constructor(private val client: SqsClient, private val queueName: String,) {
    /** Queue attributes sent with the create request (for example `VisibilityTimeout`). */
    var attributes: Map<QueueAttributeName, String>? = null

    /** Tags applied to the queue on creation. */
    var tags: Map<String, String>? = null

    internal suspend fun execute(): CreateQueueResponse = mapSqsSdkErrors(queueName, "create queue") {
        client.createQueue {
            queueName = this@CreateQueueSpec.queueName
            this@CreateQueueSpec.attributes?.let { this.attributes = it }
            this@CreateQueueSpec.tags?.let { this.tags = it }
        }
    }
}
