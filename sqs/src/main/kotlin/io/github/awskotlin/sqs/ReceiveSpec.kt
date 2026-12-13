package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.MessageSystemAttributeName
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.receiveMessage
import io.github.awskotlin.model.MessageConversionException
import io.github.awskotlin.model.MessageConverter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

/**
 * Accumulating options for a receive created by [QueueOperations.receive]. Options
 * are chained methods; the terminals [single], [singleOrNull], [list] and [flow]
 * perform the request.
 *
 * No implicit queue creation. Works with standard and FIFO queues.
 *
 * [timeout] is clamped to 0..20 seconds for long polling; negative values throw
 * [SqsClientException] with [SqsClientException.Code.VALIDATION].
 * [AcknowledgementMode.AUTO] deletes each message after successful conversion;
 * [AcknowledgementMode.MANUAL] leaves messages in flight. Conversion failures are
 * governed by [onConversionError]: with [ConversionErrorPolicy.FAIL] (the default) they
 * throw [SqsClientException] with [SqsClientException.Code.CONVERSION] and delete
 * nothing; with [ConversionErrorPolicy.SKIP] the failed messages are dropped from the
 * results and left in the queue — they are never deleted in that mode.
 */
class ReceiveSpec<T : Any> internal constructor(
    private val client: SqsClient,
    private val converter: MessageConverter,
    private val queueResolver: QueueResolver,
    private val queueNameOrUrl: String,
    private val targetType: Class<T>
) {
    private var timeout: Duration = 10.seconds
    private var acknowledgement: AcknowledgementMode = AcknowledgementMode.AUTO
    private var maxMessages: Int = 10
    private var visibilityTimeout: Duration? = null
    private var conversionErrorPolicy: ConversionErrorPolicy = ConversionErrorPolicy.FAIL

    /** Sets the long-poll wait time (default 10 seconds, clamped to 0..20). */
    fun timeout(timeout: Duration): ReceiveSpec<T> = apply { this.timeout = timeout }

    /** Sets the acknowledgement mode (default [AcknowledgementMode.AUTO]). */
    fun acknowledgement(acknowledgement: AcknowledgementMode): ReceiveSpec<T> = apply {
        this.acknowledgement = acknowledgement
    }

    /** Sets the maximum number of messages fetched per poll (1..10, default 10). */
    fun maxMessages(maxMessages: Int): ReceiveSpec<T> = apply { this.maxMessages = maxMessages }

    /** Sets the visibility timeout applied to received messages. */
    fun visibilityTimeout(visibilityTimeout: Duration): ReceiveSpec<T> = apply {
        this.visibilityTimeout = visibilityTimeout
    }

    /** Sets how conversion failures are handled (default [ConversionErrorPolicy.FAIL]). */
    fun onConversionError(policy: ConversionErrorPolicy): ReceiveSpec<T> = apply { conversionErrorPolicy = policy }

    /**
     * Receives a single message converted to [T]; throws [NoSuchElementException] when the
     * queue is empty.
     */
    suspend fun single(): SqsMessage<T> = poll(1).first()

    /** Receives a single message converted to [T], or `null` when the queue is empty. */
    suspend fun singleOrNull(): SqsMessage<T>? = poll(1).firstOrNull()

    /** Receives up to [maxMessages] messages converted to [T]; may be empty. */
    suspend fun list(): List<SqsMessage<T>> = poll(maxMessages)

    /**
     * Returns a cold flow of received messages. Each poll requests up to [maxMessages]
     * messages with the configured long-poll timeout; the flow emits every converted
     * message and completes after an empty poll.
     */
    fun flow(): Flow<SqsMessage<T>> = flow {
        while (true) {
            val batch = poll(maxMessages)
            batch.forEach { emit(it) }
            if (batch.isEmpty()) break
        }
    }

    private suspend fun poll(count: Int): List<SqsMessage<T>> {
        if (timeout.isNegative()) {
            throw SqsClientException(
                SqsClientException.Code.VALIDATION,
                "timeout must not be negative, got $timeout"
            )
        }
        if (count !in 1..10) {
            throw SqsClientException(
                SqsClientException.Code.VALIDATION,
                "maxMessages must be between 1 and 10, got $count"
            )
        }
        val waitTimeSeconds = timeout.inWholeSeconds.coerceIn(0, MAX_WAIT_TIME_SECONDS).toInt()
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val response = try {
            client.receiveMessage {
                this.queueUrl = queueUrl
                maxNumberOfMessages = count
                this.waitTimeSeconds = waitTimeSeconds
                visibilityTimeout = this@ReceiveSpec.visibilityTimeout?.inWholeSeconds?.toInt()
                messageAttributeNames = listOf("All")
                messageSystemAttributeNames = listOf(MessageSystemAttributeName.All)
            }
        } catch (e: QueueDoesNotExist) {
            throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueNameOrUrl", e)
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to receive message on $queueNameOrUrl",
                e
            )
        }
        // Convert all messages before any delete: with the FAIL policy a conversion failure
        // must leave every message in the queue.
        val messages = response.messages.orEmpty().mapNotNull { message ->
            val body = message.body ?: ""
            val payload = try {
                converter.fromBody(body, targetType)
            } catch (e: MessageConversionException) {
                if (conversionErrorPolicy == ConversionErrorPolicy.SKIP) return@mapNotNull null
                throw SqsClientException(
                    SqsClientException.Code.CONVERSION,
                    e.message ?: "Failed to deserialize message body to ${targetType.name}",
                    e
                )
            }
            SqsMessage(
                payload = payload,
                messageId = message.messageId ?: "",
                receiptHandle = message.receiptHandle ?: "",
                body = body,
                attributes = message.attributes?.mapKeys { it.key.value } ?: emptyMap(),
                messageAttributes = message.messageAttributes?.toHeaders() ?: emptyMap()
            )
        }
        if (acknowledgement == AcknowledgementMode.AUTO) {
            messages.forEach { deleteSqsMessage(client, queueUrl, it.receiptHandle, queueNameOrUrl) }
        }
        return messages
    }
}
