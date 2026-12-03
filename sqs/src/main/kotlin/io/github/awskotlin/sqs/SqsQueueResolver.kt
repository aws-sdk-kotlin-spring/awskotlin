package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.getQueueUrl
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Resolves a queue name or URL to a queue URL, caching successful name lookups.
 *
 * URLs (`https://` or `http://`) pass through unchanged. Names (including FIFO names
 * ending in `.fifo`) are resolved with `getQueueUrl`; the cache is guarded by a
 * [Mutex] so concurrent coroutines never trigger duplicate lookups for the same name.
 */
class SqsQueueResolver(private val client: SqsClient) {
    private val mutex = Mutex()
    private val cache = mutableMapOf<String, String>()

    /** Returns the queue URL for [queueNameOrUrl]. */
    suspend fun resolve(queueNameOrUrl: String): String {
        if (queueNameOrUrl.startsWith("https://") || queueNameOrUrl.startsWith("http://")) {
            return queueNameOrUrl
        }
        return mutex.withLock {
            cache.getOrPut(queueNameOrUrl) {
                val response = try {
                    client.getQueueUrl { queueName = queueNameOrUrl }
                } catch (e: QueueDoesNotExist) {
                    throw SqsClientException(
                        SqsClientException.Code.NOT_FOUND,
                        "Queue not found: $queueNameOrUrl",
                        e
                    )
                }
                response.queueUrl ?: throw SqsClientException(
                    SqsClientException.Code.NOT_FOUND,
                    "Queue not found: $queueNameOrUrl"
                )
            }
        }
    }

    /**
     * Drops any cached URL for [queueNameOrUrl] so the next [resolve] re-queries SQS.
     * Used after [SqsTemplate.deleteQueue] and when delete observes a modeled not-found.
     */
    suspend fun invalidate(queueNameOrUrl: String) {
        if (queueNameOrUrl.startsWith("https://") || queueNameOrUrl.startsWith("http://")) return
        mutex.withLock { cache.remove(queueNameOrUrl) }
    }
}
