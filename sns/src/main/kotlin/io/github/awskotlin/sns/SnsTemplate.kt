package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic
import aws.sdk.kotlin.services.sns.getTopicAttributes
import aws.sdk.kotlin.services.sns.model.NotFoundException
import aws.sdk.kotlin.services.sns.unsubscribe
import io.github.awskotlin.model.KotlinxMessageConverter
import io.github.awskotlin.model.MessageConverter
import aws.sdk.kotlin.services.sns.model.SnsException as SdkSnsException

/**
 * Entry point for fluent SNS operations backed by the AWS SDK for Kotlin [SnsClient].
 *
 * Runtime publish / subscribe: [topic].
 * Administrative topic ops (prefer CLI / console / IaC in production): [createTopic],
 * [topicExists], [deleteTopic].
 */
class SnsTemplate(
    private val client: SnsClient,
    private val topicResolver: TopicResolver = TopicResolver(client),
    private val converter: MessageConverter = KotlinxMessageConverter()
) {
    /** Returns runtime operations scoped to [topicNameOrArn]. No request is made. */
    fun topic(topicNameOrArn: String): TopicOperations =
        DefaultTopicOperations(client, topicResolver, converter, topicNameOrArn)

    /**
     * Creates a topic named [name]; options via [configure] ([CreateTopicSpec]).
     * Idempotent for an existing topic name.
     */
    suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit = {}): String =
        CreateTopicSpec(client, name).apply(configure).execute()

    /**
     * Returns `true` when the topic identified by [topicNameOrArn] exists.
     * Unresolvable names and modeled [NotFoundException] map to `false`; other SDK failures
     * become [SnsClientException.Code.OPERATION]. Stale resolver cache entries are invalidated
     * on [NotFoundException].
     */
    suspend fun topicExists(topicNameOrArn: String): Boolean = try {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.getTopicAttributes { this.topicArn = topicArn }
        true
    } catch (e: SnsClientException) {
        if (e.code == SnsClientException.Code.NOT_FOUND) false else throw e
    } catch (e: NotFoundException) {
        topicResolver.invalidate(topicNameOrArn)
        false
    } catch (e: SdkSnsException) {
        throw SnsClientException(
            SnsClientException.Code.OPERATION,
            "Failed to check whether topic $topicNameOrArn exists",
            e
        )
    }

    /** Deletes the topic identified by [topicNameOrArn]. */
    suspend fun deleteTopic(topicNameOrArn: String) {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        try {
            client.deleteTopic { this.topicArn = topicArn }
            topicResolver.invalidate(topicNameOrArn)
        } catch (e: NotFoundException) {
            topicResolver.invalidate(topicNameOrArn)
            throw SnsClientException(
                SnsClientException.Code.NOT_FOUND,
                "Topic not found: $topicNameOrArn",
                e
            )
        } catch (e: SdkSnsException) {
            throw SnsClientException(
                SnsClientException.Code.OPERATION,
                "Failed to delete topic $topicNameOrArn",
                e
            )
        }
    }

    /** Cancels the subscription identified by [subscriptionArn]. */
    suspend fun unsubscribe(subscriptionArn: String) {
        client.unsubscribe { this.subscriptionArn = subscriptionArn }
    }
}
