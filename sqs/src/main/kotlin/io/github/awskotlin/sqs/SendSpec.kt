package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.MessageAttributeValue
import aws.sdk.kotlin.services.sqs.sendMessage
import io.github.awskotlin.common.OperationException
import kotlin.time.Duration

/**
 * Configuration receiver for [QueueOperations.send]. The commonly-used delay is a direct
 * parameter on [QueueOperations.send]; the remaining options are set by calling the option
 * methods inside the send configuration lambda. The internal terminal [execute] performs
 * the request.
 */
class SendSpec internal constructor(
    private val client: SqsClient,
    private val converter: SqsMessageConverter,
    private val queueResolver: SqsQueueResolver,
    private val queueNameOrUrl: String,
    private val payload: Any,
    private val delay: Duration?,
) {
    private var messageAttributes: Map<String, MessageAttributeValue>? = null
    private var messageGroupId: String? = null
    private var messageDeduplicationId: String? = null

    /** Sets custom message attributes sent alongside the payload. */
    fun messageAttributes(messageAttributes: Map<String, MessageAttributeValue>) {
        this.messageAttributes = messageAttributes
    }

    /** Sets the FIFO message group id. */
    fun messageGroupId(messageGroupId: String) {
        this.messageGroupId = messageGroupId
    }

    /** Sets the FIFO message deduplication id. */
    fun messageDeduplicationId(messageDeduplicationId: String) {
        this.messageDeduplicationId = messageDeduplicationId
    }

    /** Sends the payload with the configured options. */
    internal suspend fun execute(): SendResult {
        val delaySeconds = delay?.inWholeSeconds
        if (delaySeconds != null && delaySeconds !in 0..MAX_DELAY_SECONDS) {
            throw OperationException("delay must be between 0 and $MAX_DELAY_SECONDS seconds, got $delay")
        }
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val body = converter.toBody(payload)
        val response = mapSqsSdkErrors(queueNameOrUrl, "send message") {
            client.sendMessage {
                this.queueUrl = queueUrl
                messageBody = body
                this.delaySeconds = delaySeconds?.toInt()
                messageAttributes = this@SendSpec.messageAttributes
                messageGroupId = this@SendSpec.messageGroupId
                messageDeduplicationId = this@SendSpec.messageDeduplicationId
            }
        }
        return SendResult(
            messageId = response.messageId,
            sequenceNumber = response.sequenceNumber,
        )
    }
}
