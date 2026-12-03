package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.unsubscribe

/**
 * Entry point for fluent SNS operations backed by the AWS SDK for Kotlin [SnsClient].
 *
 * Obtain topic-scoped operations with [topic]; the selector accepts a topic name or ARN
 * and is resolved lazily on the first terminal. Create and exists follow the same
 * resource pattern as SQS queues and S3 buckets via [TopicOperations.create] /
 * [TopicOperations.exists]. [createTopic] is a convenience that delegates to
 * `topic(name).create`.
 */
class SnsTemplate(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver = SnsTopicResolver(client)
) {
    /** Returns operations scoped to the topic identified by [topicNameOrArn]. No request is made. */
    fun topic(topicNameOrArn: String): TopicOperations = TopicOperations(client, topicResolver, topicNameOrArn)

    /**
     * Creates a topic named [name]; options are set by calling the option methods in the
     * optional trailing [configure] lambda ([CreateTopicSpec] receiver). Equivalent to
     * `topic(name).create(configure)`. Creation is idempotent.
     */
    suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit = {}): String =
        topic(name).create(configure)

    /** Cancels the subscription identified by [subscriptionArn]. */
    suspend fun unsubscribe(subscriptionArn: String) {
        client.unsubscribe { this.subscriptionArn = subscriptionArn }
    }
}
