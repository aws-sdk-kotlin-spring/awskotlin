package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.sendMessage
import io.github.awskotlin.model.Header
import io.github.awskotlin.model.MessageConversionException
import io.github.awskotlin.model.MessageConverter
import kotlin.time.Duration
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

/**
 * Configuration receiver for [QueueOperations.send]. The commonly-used delay is a direct
 * parameter on [QueueOperations.send]; the remaining options are set by calling the option
 * methods inside the send configuration lambda. The internal terminal [execute] performs
 * the request.
 */
class SendSpec internal constructor(
    private val client: SqsClient,
    private val converter: MessageConverter,
    private val queueResolver: QueueResolver,
    private val queueNameOrUrl: String,
    private val payload: Any,
    private val delay: Duration?
) {
    private var messageAttributes: Map<String, Header>? = null
    private var messageGroupId: String? = null
    private var messageDeduplicationId: String? = null

    /** Sets custom message attributes sent alongside the payload. */
    fun messageAttributes(messageAttributes: Map<String, Header>) {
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
            throw SqsClientException(
                SqsClientException.Code.VALIDATION,
                "delay must be between 0 and $MAX_DELAY_SECONDS seconds, got $delay"
            )
        }
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val body = try {
            converter.toBody(payload)
        } catch (e: MessageConversionException) {
            throw SqsClientException(
                SqsClientException.Code.CONVERSION,
                e.message ?: "Failed to serialize payload of type ${payload.javaClass.name} to a message body",
                e
            )
        }
        val response = try {
            client.sendMessage {
                this.queueUrl = queueUrl
                messageBody = body
                this.delaySeconds = delaySeconds?.toInt()
                messageAttributes = this@SendSpec.messageAttributes?.toSqsAttributes()
                messageGroupId = this@SendSpec.messageGroupId
                messageDeduplicationId = this@SendSpec.messageDeduplicationId
            }
        } catch (e: QueueDoesNotExist) {
            throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueNameOrUrl", e)
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to send message on $queueNameOrUrl",
                e
            )
        }
        return SendResult(
            messageId = response.messageId,
            sequenceNumber = response.sequenceNumber
        )
    }
}
