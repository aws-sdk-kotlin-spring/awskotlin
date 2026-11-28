package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.MessageAttributeValue
import aws.sdk.kotlin.services.sqs.model.SendMessageResponse
import aws.sdk.kotlin.services.sqs.sendMessage
import kotlin.time.Duration

/**
 * Configuration receiver for [QueueOperations.send]. Options are set as
 * properties inside the send configuration lambda; the internal terminal
 * [execute] performs the request.
 */
class SendSpec internal constructor(
    private val client: SqsClient,
    private val converter: SqsMessageConverter,
    private val queueResolver: SqsQueueResolver,
    private val queueNameOrUrl: String,
    private val payload: Any,
) {
    /**
     * Delays delivery by this duration (0..900 seconds; invalid values throw
     * [SqsOperationException] when [execute] runs).
     */
    var delay: Duration? = null

    /** Custom message attributes sent alongside the payload. */
    var messageAttributes: Map<String, MessageAttributeValue>? = null

    /** The FIFO message group id. */
    var messageGroupId: String? = null

    /** The FIFO message deduplication id. */
    var messageDeduplicationId: String? = null

    /** Sends the payload with the configured options. */
    internal suspend fun execute(): SendMessageResponse {
        val delaySeconds = delay?.inWholeSeconds
        if (delaySeconds != null && delaySeconds !in 0..MAX_DELAY_SECONDS) {
            throw SqsOperationException("delay must be between 0 and $MAX_DELAY_SECONDS seconds, got $delay")
        }
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val body = converter.toBody(payload)
        return mapSqsSdkErrors(queueNameOrUrl, "send message") {
            client.sendMessage {
                this.queueUrl = queueUrl
                messageBody = body
                this.delaySeconds = delaySeconds?.toInt()
                messageAttributes = this@SendSpec.messageAttributes
                messageGroupId = this@SendSpec.messageGroupId
                messageDeduplicationId = this@SendSpec.messageDeduplicationId
            }
        }
    }
}
