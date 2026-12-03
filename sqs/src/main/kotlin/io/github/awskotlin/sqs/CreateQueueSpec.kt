package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.createQueue
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

/**
 * Configuration receiver for [QueueAdminOperations.create]. Options are set by calling the
 * option methods inside the create configuration lambda; the internal terminal
 * [execute] creates the queue and returns its URL in [CreateQueueResult.queueUrl].
 *
 * Creation is idempotent when the queue already exists with identical attributes.
 * SDK errors are mapped to typed template errors with the original cause preserved.
 */
class CreateQueueSpec internal constructor(private val client: SqsClient, private val queueName: String) {
    private var attributes: Map<QueueAttributeName, String>? = null
    private var tags: Map<String, String>? = null

    /** Sets queue attributes sent with the create request (for example `VisibilityTimeout`). */
    fun attributes(attributes: Map<QueueAttributeName, String>) {
        this.attributes = attributes
    }

    /** Sets tags applied to the queue on creation. */
    fun tags(tags: Map<String, String>) {
        this.tags = tags
    }

    /** Creates the queue with the configured options. */
    internal suspend fun execute(): CreateQueueResult {
        val response = try {
            client.createQueue {
                queueName = this@CreateQueueSpec.queueName
                this@CreateQueueSpec.attributes?.let { this.attributes = it }
                this@CreateQueueSpec.tags?.let { this.tags = it }
            }
        } catch (e: QueueDoesNotExist) {
            throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueName", e)
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to create queue on $queueName",
                e
            )
        }
        return CreateQueueResult(
            queueUrl =
            response.queueUrl
                ?: throw SqsClientException(
                    SqsClientException.Code.RESPONSE,
                    "CreateQueue returned no queue URL for $queueName"
                )
        )
    }
}
