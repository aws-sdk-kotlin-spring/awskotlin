package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.changeMessageVisibility
import aws.sdk.kotlin.services.sqs.deleteMessage
import aws.sdk.kotlin.services.sqs.deleteMessageBatch
import aws.sdk.kotlin.services.sqs.model.DeleteMessageBatchRequestEntry
import aws.sdk.kotlin.services.sqs.model.MessageNotInflight
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.model.ReceiptHandleIsInvalid
import kotlin.time.Duration
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

/**
 * Queue-scoped SQS operations. Created via [SqsTemplate.queue].
 *
 * The selector (queue name or URL, including FIFO `.fifo` names) is resolved lazily
 * on the first terminal that needs a URL. Create this queue with [create] (idempotent
 * when the queue already exists with identical attributes). For FIFO queues, set
 * `FifoQueue` (and related) attributes on create and use [SendSpec.messageGroupId] /
 * [SendSpec.messageDeduplicationId] when sending.
 *
 * [create] and [send] are direct suspend terminals that accept an optional trailing
 * configuration lambda for rich options. [receive] returns a [ReceiveSpec]
 * configured by chained methods; its terminals [ReceiveSpec.single],
 * [ReceiveSpec.singleOrNull], [ReceiveSpec.list] and [ReceiveSpec.flow] perform the
 * request. [url], [exists], [acknowledge] and [reject] execute directly.
 *
 * Modeled SDK errors are mapped to [SqsClientException] with the original cause
 * preserved: `QueueDoesNotExist` becomes [SqsClientException.Code.NOT_FOUND];
 * `ReceiptHandleIsInvalid`, `MessageNotInflight` and other [SdkSqsException]s become
 * [SqsClientException.Code.OPERATION].
 */
class QueueOperations internal constructor(
    private val client: SqsClient,
    private val converter: SqsMessageConverter,
    private val queueResolver: SqsQueueResolver,
    private val queueNameOrUrl: String
) {
    /**
     * Creates this queue; options are set by calling the option methods in the
     * optional trailing [configure] lambda ([CreateQueueSpec] receiver). A direct
     * suspend terminal that returns the create result with the queue URL. Creation
     * is idempotent when the queue already exists with identical attributes.
     *
     * Same resource pattern as [io.github.awskotlin.s3.BucketOperations.create] and
     * [io.github.awskotlin.sns.TopicOperations.create]: scoped `create { }` plus
     * [exists]. The selector passed to [SqsTemplate.queue] is used as the queue name.
     */
    suspend fun create(configure: CreateQueueSpec.() -> Unit = {}): CreateQueueResult =
        CreateQueueSpec(client, queueNameOrUrl).apply(configure).execute()

    /**
     * Sends [payload]; the commonly-used [delay] is a direct parameter (0..900 seconds;
     * invalid values throw [SqsClientException] with [SqsClientException.Code.VALIDATION]),
     * and the remaining options are set by calling the option methods in the optional
     * trailing [configure] lambda ([SendSpec] receiver). A direct suspend terminal that
     * returns the send result.
     */
    suspend fun send(payload: Any, delay: Duration? = null, configure: SendSpec.() -> Unit = {}): SendResult =
        SendSpec(client, converter, queueResolver, queueNameOrUrl, payload, delay).apply(configure).execute()

    /**
     * Returns accumulating options for receiving messages converted to [targetType].
     * No request is made until [ReceiveSpec.single] (one message, throws if empty),
     * [ReceiveSpec.singleOrNull] (one message or `null`), [ReceiveSpec.list] (a batch)
     * or [ReceiveSpec.flow] (polled batches until an empty poll).
     */
    fun <T : Any> receive(targetType: Class<T>): ReceiveSpec<T> =
        ReceiveSpec(client, converter, queueResolver, queueNameOrUrl, targetType)

    /** Returns the resolved queue URL for the selector. */
    suspend fun url(): String = queueResolver.resolve(queueNameOrUrl)

    /**
     * Returns `true` when the queue exists.
     *
     * [SqsClientException.Code.NOT_FOUND] maps to `false`; every other
     * [SqsClientException] propagates. Same contract as S3 bucket / SNS topic
     * [exists][io.github.awskotlin.s3.BucketOperations.exists].
     */
    suspend fun exists(): Boolean = try {
        queueResolver.resolve(queueNameOrUrl)
        true
    } catch (e: SqsClientException) {
        if (e.code == SqsClientException.Code.NOT_FOUND) false else throw e
    }

    /** Deletes the message from the queue using its receipt handle. */
    suspend fun acknowledge(message: SqsMessage<*>) {
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        deleteSqsMessage(client, queueUrl, message.receiptHandle, queueNameOrUrl)
    }

    /**
     * Deletes the messages in a single batch request. When the SDK reports partial
     * failures, [SqsClientException] with [SqsClientException.Code.OPERATION] is thrown
     * naming the failed entries.
     */
    suspend fun acknowledge(messages: List<SqsMessage<*>>) {
        if (messages.isEmpty()) return
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        val response = try {
            client.deleteMessageBatch {
                this.queueUrl = queueUrl
                entries =
                    messages.mapIndexed { index, message ->
                        DeleteMessageBatchRequestEntry {
                            id = (index + 1).toString()
                            receiptHandle = message.receiptHandle
                        }
                    }
            }
        } catch (e: QueueDoesNotExist) {
            throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueNameOrUrl", e)
        } catch (e: ReceiptHandleIsInvalid) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Cannot delete messages: receipt handle is invalid or expired",
                e
            )
        } catch (e: MessageNotInflight) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Cannot delete messages: message is not in flight",
                e
            )
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to delete messages on $queueNameOrUrl",
                e
            )
        }
        val failed = response.failed.orEmpty()
        if (failed.isNotEmpty()) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to delete ${failed.size} message(s) on $queueNameOrUrl: " +
                    failed.joinToString { it.message ?: "unknown error" }
            )
        }
    }

    /** Makes the message immediately visible again by setting its visibility timeout to 0. */
    suspend fun reject(message: SqsMessage<*>) {
        val queueUrl = queueResolver.resolve(queueNameOrUrl)
        try {
            client.changeMessageVisibility {
                this.queueUrl = queueUrl
                receiptHandle = message.receiptHandle
                visibilityTimeout = 0
            }
        } catch (e: QueueDoesNotExist) {
            throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueNameOrUrl", e)
        } catch (e: ReceiptHandleIsInvalid) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Cannot reject message: receipt handle is invalid or expired",
                e
            )
        } catch (e: MessageNotInflight) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Cannot reject message: message is not in flight",
                e
            )
        } catch (e: SdkSqsException) {
            throw SqsClientException(
                SqsClientException.Code.OPERATION,
                "Failed to reject message on $queueNameOrUrl",
                e
            )
        }
    }
}

/** Reified convenience overload of [QueueOperations.receive]. */
inline fun <reified T : Any> QueueOperations.receive(): ReceiveSpec<T> = receive(T::class.java)

internal const val MAX_DELAY_SECONDS = 900L
internal const val MAX_WAIT_TIME_SECONDS = 20L

internal suspend fun deleteSqsMessage(
    client: SqsClient,
    queueUrl: String,
    receiptHandle: String,
    queueNameOrUrl: String = queueUrl
) {
    try {
        client.deleteMessage {
            this.queueUrl = queueUrl
            this.receiptHandle = receiptHandle
        }
    } catch (e: QueueDoesNotExist) {
        throw SqsClientException(SqsClientException.Code.NOT_FOUND, "Queue not found: $queueNameOrUrl", e)
    } catch (e: ReceiptHandleIsInvalid) {
        throw SqsClientException(
            SqsClientException.Code.OPERATION,
            "Cannot delete message: receipt handle is invalid or expired",
            e
        )
    } catch (e: MessageNotInflight) {
        throw SqsClientException(
            SqsClientException.Code.OPERATION,
            "Cannot delete message: message is not in flight",
            e
        )
    } catch (e: SdkSqsException) {
        throw SqsClientException(
            SqsClientException.Code.OPERATION,
            "Failed to delete message on $queueNameOrUrl",
            e
        )
    }
}
