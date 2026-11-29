package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.unsubscribe

/**
 * Entry point for fluent SNS operations backed by the AWS SDK for Kotlin [SnsClient].
 *
 * Obtain topic-scoped operations with [topic]; the selector accepts a topic name or ARN
 * and is resolved lazily on the first terminal. No implicit topic creation is performed.
 */
class SnsTemplate(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver = SnsTopicResolver(client),
) {
    /** Returns operations scoped to the topic identified by [topicNameOrArn]. No request is made. */
    fun topic(topicNameOrArn: String): TopicOperations = TopicOperations(client, topicResolver, topicNameOrArn)

    /**
     * Returns accumulating options for creating a topic named [name]. The suspend terminal
     * [CreateTopicSpec.send] creates the topic and returns its ARN. Creation is idempotent.
     */
    fun createTopic(name: String): CreateTopicSpec = CreateTopicSpec(client, name)

    /** Cancels the subscription identified by [subscriptionArn]. */
    suspend fun unsubscribe(subscriptionArn: String) {
        client.unsubscribe { this.subscriptionArn = subscriptionArn }
    }
}
