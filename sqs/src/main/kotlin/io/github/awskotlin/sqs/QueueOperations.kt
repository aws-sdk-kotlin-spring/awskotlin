package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.changeMessageVisibility
import aws.sdk.kotlin.services.sqs.deleteMessage
import aws.sdk.kotlin.services.sqs.model.ChangeMessageVisibilityResponse
import aws.sdk.kotlin.services.sqs.model.CreateQueueResponse
import aws.sdk.kotlin.services.sqs.model.DeleteMessageResponse
import aws.sdk.kotlin.services.sqs.model.MessageNotInflight
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.model.ReceiptHandleIsInvalid
import aws.sdk.kotlin.services.sqs.model.SendMessageResponse
import aws.sdk.kotlin.services.sqs.model.SqsException

/**
 * Queue-scoped SQS operations. Created via [SqsTemplate.queue].
 *
 * Standard queues only; no implicit queue creation.
 *
 * [send] is a suspend terminal that executes the request directly and accepts an
 * optional trailing configuration lambda ([SendSpec] receiver) for rich options.
 * [receive] returns a [ReceiveSpec] configured by an optional lambda; its terminals
 * [ReceiveSpec.single], [ReceiveSpec.singleOrNull] and [ReceiveSpec.list] perform the
 * request. [create] is a suspend terminal with an optional [CreateQueueSpec] lambda;
 * [acknowledge] and [reject] execute directly.
 *
 * Modeled SDK errors are mapped to typed template errors with the original cause
 * preserved: `QueueDoesNotExist` becomes [SqsQueueNotFoundException];
 * `ReceiptHandleIsInvalid`, `MessageNotInflight` and other [SqsException]s become
 * [SqsOperationException].
 */
class QueueOperations internal constructor(
    private val client: SqsClient,
    private val converter: SqsMessageConverter,
    private val queueResolver: SqsQueueResolver,
    private val queueNameOrUrl: String,
) {
    /**
     * Creates this queue (the selector is used as the queue name); options are set as
     * properties in the optional [configure] lambda ([CreateQueueSpec] receiver). A direct
     * suspend terminal that returns the create response with the queue URL.
     */
    suspend fun create(configure: CreateQueueSpec.() -> Unit = {}): CreateQueueResponse =
        CreateQueueSpec(client, queueNameOrUrl).apply(configure).execute()

    /** Sends [payload]; options are set as properties in the optional [configure] lambda. */
    suspend fun send(payload: Any, configure: SendSpec.() -> Unit = {},): SendMessageResponse =
        SendSpec(client, converter, queueResolver, queueNameOrUrl, payload).apply(configure).execute()

    /**
     * Returns a [ReceiveSpec] for receiving messages converted to [targetType]; options are
     * set as properties in the optional [configure] lambda. Terminate with
     * [ReceiveSpec.single] (one message, throws if empty), [ReceiveSpec.singleOrNull]
     * (one message or `null`), or [ReceiveSpec.list] (a batch). No request is made until a
     * terminal is called.
     */
    fun <T : Any> receive(targetType: Class<T>, configure: ReceiveSpec<T>.() -> Unit = {},): ReceiveSpec<T> =
        ReceiveSpec(client, converter, queueResolver, queueNameOrUrl, targetType).apply(configure)

    /** Deletes the message from the queue using its receipt handle. */
    suspend fun acknowledge(message: SqsMessage<*>): DeleteMessageResponse {
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        return deleteSqsMessage(client, queueUrl, message.receiptHandle, queueNameOrUrl)
    }

    /** Makes the message immediately visible again by setting its visibility timeout to 0. */
    suspend fun reject(message: SqsMessage<*>): ChangeMessageVisibilityResponse {
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        return mapSqsSdkErrors(queueNameOrUrl, "reject message") {
            client.changeMessageVisibility {
                this.queueUrl = queueUrl
                receiptHandle = message.receiptHandle
                visibilityTimeout = 0
            }
        }
    }
}

/** Reified convenience overload of [QueueOperations.receive]. */
inline fun <reified T : Any> QueueOperations.receive(
    noinline configure: ReceiveSpec<T>.() -> Unit = {},
): ReceiveSpec<T> = receive(T::class.java, configure)

internal const val MAX_DELAY_SECONDS = 900L
internal const val MAX_WAIT_TIME_SECONDS = 20L

internal suspend fun deleteSqsMessage(
    client: SqsClient,
    queueUrl: String,
    receiptHandle: String,
    queueNameOrUrl: String = queueUrl,
): DeleteMessageResponse = mapSqsSdkErrors(queueNameOrUrl, "delete message") {
    client.deleteMessage {
        this.queueUrl = queueUrl
        this.receiptHandle = receiptHandle
    }
}

internal inline fun <R> mapSqsSdkErrors(queueNameOrUrl: String, operation: String, block: () -> R): R = try {
    block()
} catch (e: QueueDoesNotExist) {
    throw SqsQueueNotFoundException(queueNameOrUrl, e)
} catch (e: ReceiptHandleIsInvalid) {
    throw SqsOperationException("Cannot $operation: receipt handle is invalid or expired", e)
} catch (e: MessageNotInflight) {
    throw SqsOperationException("Cannot $operation: message is not in flight", e)
} catch (e: SqsException) {
    throw SqsOperationException("Failed to $operation on $queueNameOrUrl", e)
}
