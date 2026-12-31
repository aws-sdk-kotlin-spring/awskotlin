package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.MessageAttributeValue
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.model.SendMessageBatchRequestEntry
import aws.sdk.kotlin.services.sqs.sendMessageBatch
import kotlin.time.Duration
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

/**
 * Configuration receiver for [QueueOperations.sendBatch]. The commonly-used delay is a
 * direct parameter on [QueueOperations.sendBatch]; the remaining options are set by calling
 * the option methods inside the send configuration lambda and applied to every entry. The
 * internal terminal [execute] performs the request.
 */
class SendBatchSpec internal constructor(
    private val client: SqsClient,
    private val converter: MessageConverter,
    private val queueResolver: QueueResolver,
    private val queueNameOrUrl: String,
    private val payloads: List<Any>,
    private val delay: Duration?
) {
    private var messageAttributes: Map<String, MessageAttributeValue>? = null
    private var messageGroupId: String? = null
    private var messageDeduplicationId: String? = null

    /** Sets custom message attributes sent alongside every payload. */
    fun messageAttributes(messageAttributes: Map<String, MessageAttributeValue>) {
        this.messageAttributes = messageAttributes
    }

    /** Sets the FIFO message group id applied to every entry. */
    fun messageGroupId(messageGroupId: String) {
        this.messageGroupId = messageGroupId
    }

    /** Sets the FIFO message deduplication id applied to every entry. */
    fun messageDeduplicationId(messageDeduplicationId: String) {
        this.messageDeduplicationId = messageDeduplicationId
    }

    /** Sends the payloads with the configured options. */
    internal suspend fun execute(): List<SendResult> {
        if (payloads.isEmpty()) return emptyList()
        if (payloads.size > MAX_SEND_BATCH_SIZE) {
            throw SqsClientException(
                SqsClientException.Code.VALIDATION,
                "sendBatch accepts at most $MAX_SEND_BATCH_SIZE messages, got ${payloads.size}"
            )
        }
        val delaySeconds = delay?.inWholeSeconds
        if (delaySeconds != null && delaySeconds !in 0..MAX_DELAY_SECONDS) {
            throw SqsClientException(
                SqsClientException.Code.VALIDATION,
                "delay must be between 0 and $MAX_DELAY_SECONDS seconds, got $delay"
            )
        }
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val entries =
            payloads.mapIndexed { index, payload ->
                SendMessageBatchRequestEntry {
                    id = (index + 1).toString()
                    messageBody = converter.toBody(payload)
                    this.delaySeconds = delaySeconds?.toInt()
                    messageAttributes = this@SendBatchSpec.messageAttributes
                    messageGroupId = this@SendBatchSpec.messageGroupId
                    messageDeduplicationId = this@SendBatchSpec.messageDeduplicationId
                }
            }
        val response = try {
            client.sendMessageBatch {
                this.queueUrl = queueUrl
                this.entries = entries
            }
        } catch (e: QueueDoesNotExist) {
            throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueNameOrUrl", e)
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to send messages on $queueNameOrUrl",
                e
            )
        }
        val failed = response.failed.orEmpty()
        if (failed.isNotEmpty()) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to send ${failed.size} message(s) on $queueNameOrUrl: " +
                    failed.joinToString { it.message ?: "unknown error" }
            )
        }
        val successfulById = response.successful.orEmpty().associateBy { it.id }
        return payloads.indices.map { index ->
            val id = (index + 1).toString()
            val entry = successfulById[id]
                ?: throw SqsClientException(
                    SqsClientException.Code.RESPONSE,
                    "SendMessageBatch response omitted result for entry $id on $queueNameOrUrl"
                )
            SendResult(
                messageId = entry.messageId,
                sequenceNumber = entry.sequenceNumber
            )
        }
    }
}
