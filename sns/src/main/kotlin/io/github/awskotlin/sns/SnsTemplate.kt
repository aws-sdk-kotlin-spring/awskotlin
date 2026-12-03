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
    private val topicResolver: SnsTopicResolver = SnsTopicResolver(client)
) : SnsOperations {
    /** Returns operations scoped to the topic identified by [topicNameOrArn]. No request is made. */
    override fun topic(topicNameOrArn: String): TopicOperations =
        DefaultTopicOperations(client, topicResolver, topicNameOrArn)

    /**
     * Creates a topic named [name]; options are set by calling the option methods in the
     * optional trailing [configure] lambda ([CreateTopicSpec] receiver). A direct suspend
     * terminal that returns the topic ARN. Creation is idempotent.
     */
    override suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit): String =
        CreateTopicSpec(client, name).apply(configure).execute()

    /** Cancels the subscription identified by [subscriptionArn]. */
    override suspend fun unsubscribe(subscriptionArn: String) {
        client.unsubscribe { this.subscriptionArn = subscriptionArn }
    }
}
