package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.listTopics
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Resolves a topic name or ARN to a topic ARN, caching successful name lookups.
 *
 * ARNs (`arn:`) pass through unchanged. Names are resolved by searching `ListTopics`
 * pages for an ARN with the `:name` suffix; the cache is guarded by a [Mutex] so
 * concurrent coroutines never trigger duplicate searches for the same name.
 */
class SnsTopicResolver(private val client: SnsClient) {
    private val mutex = Mutex()
    private val cache = mutableMapOf<String, String>()

    /** Returns the topic ARN for [topicNameOrArn]. */
    suspend fun resolve(topicNameOrArn: String): String {
        if (topicNameOrArn.startsWith("arn:")) return topicNameOrArn
        return mutex.withLock {
            cache.getOrPut(topicNameOrArn) { search(topicNameOrArn) }
        }
    }

    /**
     * Drops cached name→ARN entries for [topicNameOrArn].
     *
     * When [topicNameOrArn] is an ARN, every cache entry whose value equals that ARN is
     * removed. When it is a name, only that name's entry is removed. Call this after an
     * SNS call proves the topic is gone (for example `GetTopicAttributes` → NotFound) so
     * a later [resolve] does not reuse a stale ARN.
     */
    suspend fun invalidate(topicNameOrArn: String) {
        mutex.withLock {
            if (topicNameOrArn.startsWith("arn:")) {
                cache.entries.removeIf { it.value == topicNameOrArn }
            } else {
                cache.remove(topicNameOrArn)
            }
        }
    }

    private suspend fun search(name: String): String {
        var nextToken: String? = null
        do {
            val response = client.listTopics { this.nextToken = nextToken }
            val match = response.topics?.firstOrNull { it.topicArn?.endsWith(":$name") == true }?.topicArn
            if (match != null) return match
            nextToken = response.nextToken
        } while (nextToken != null)
        throw SnsClientException(SnsClientException.Code.NOT_FOUND, "Topic not found: $name")
    }
}
