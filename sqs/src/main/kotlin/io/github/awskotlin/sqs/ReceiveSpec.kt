package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.MessageSystemAttributeName
import aws.sdk.kotlin.services.sqs.receiveMessage
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Configuration receiver returned by [QueueOperations.receive]. Options are set as
 * properties inside the receive configuration lambda; the terminals [single],
 * [singleOrNull] and [list] perform the request.
 *
 * Standard queues only; no implicit queue creation.
 *
 * [timeout] is clamped to 0..20 seconds for long polling; negative values throw
 * [SqsOperationException]. [SqsAcknowledgementMode.AUTO] deletes each message
 * after successful conversion; [SqsAcknowledgementMode.MANUAL] leaves messages
 * in flight. Conversion failures never delete any message.
 */
class ReceiveSpec<T : Any> internal constructor(
    private val client: SqsClient,
    private val converter: SqsMessageConverter,
    private val queueResolver: SqsQueueResolver,
    private val queueNameOrUrl: String,
    private val targetType: Class<T>,
) {
    /** The long-poll wait time (default 10 seconds, clamped to 0..20). */
    var timeout: Duration = 10.seconds

    /** The acknowledgement mode (default [SqsAcknowledgementMode.AUTO]). */
    var acknowledgement: SqsAcknowledgementMode = SqsAcknowledgementMode.AUTO

    /** The maximum number of messages fetched by [list] (1..10, default 10). */
    var maxMessages: Int = 10

    /** The visibility timeout applied to received messages. */
    var visibilityTimeout: Duration? = null

    /**
     * Receives a single message converted to [T]; throws [NoSuchElementException] when the
     * queue is empty.
     */
    suspend fun single(): SqsMessage<T> = poll(1).first()

    /** Receives a single message converted to [T], or `null` when the queue is empty. */
    suspend fun singleOrNull(): SqsMessage<T>? = poll(1).firstOrNull()

    /** Receives up to [maxMessages] messages converted to [T]; may be empty. */
    suspend fun list(): List<SqsMessage<T>> = poll(maxMessages)

    private suspend fun poll(count: Int): List<SqsMessage<T>> {
        if (timeout.isNegative()) {
            throw SqsOperationException("timeout must not be negative, got $timeout")
        }
        if (count !in 1..10) {
            throw SqsOperationException("maxMessages must be between 1 and 10, got $count")
        }
        val waitTimeSeconds = timeout.inWholeSeconds.coerceIn(0, MAX_WAIT_TIME_SECONDS).toInt()
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val response = mapSqsSdkErrors(queueNameOrUrl, "receive message") {
            client.receiveMessage {
                this.queueUrl = queueUrl
                maxNumberOfMessages = count
                this.waitTimeSeconds = waitTimeSeconds
                visibilityTimeout = this@ReceiveSpec.visibilityTimeout?.inWholeSeconds?.toInt()
                messageAttributeNames = listOf("All")
                messageSystemAttributeNames = listOf(MessageSystemAttributeName.All)
            }
        }
        // Convert ALL messages before any delete: a conversion failure must leave every message in the queue.
        val messages = response.messages.orEmpty().map { message ->
            val body = message.body ?: ""
            SqsMessage(
                payload = converter.fromBody(body, targetType),
                messageId = message.messageId ?: "",
                receiptHandle = message.receiptHandle ?: "",
                body = body,
                attributes = message.attributes?.mapKeys { it.key.value } ?: emptyMap(),
                messageAttributes = message.messageAttributes ?: emptyMap(),
            )
        }
        if (acknowledgement == SqsAcknowledgementMode.AUTO) {
            messages.forEach { deleteSqsMessage(client, queueUrl, it.receiptHandle, queueNameOrUrl) }
        }
        return messages
    }
}
