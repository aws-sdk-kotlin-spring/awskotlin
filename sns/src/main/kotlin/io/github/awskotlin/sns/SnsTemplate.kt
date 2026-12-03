package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.unsubscribe

/**
 * Entry point for fluent SNS operations backed by the AWS SDK for Kotlin [SnsClient].
 *
 * Runtime publish / subscribe: [topic].
 * Administrative create / exists / delete topic: [admin].
 *
 * [createTopic] is a thin convenience for initializers (for example SNS→SQS fan-out) that
 * delegates to [SnsAdmin] / [TopicAdminOperations.create].
 */
class SnsTemplate(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver = SnsTopicResolver(client)
) {
    /** Returns runtime operations scoped to [topicNameOrArn]. No request is made. */
    fun topic(topicNameOrArn: String): TopicOperations = TopicOperations(client, topicResolver, topicNameOrArn)

    /** Returns administrative topic operations (create / exists / delete). */
    fun admin(): SnsAdmin = SnsAdmin(client, topicResolver)

    /**
     * Creates a topic named [name]. Equivalent to `admin().topic(name).create(configure)`.
     * Prefer [admin] in application code; this remains for starter initializers.
     */
    suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit = {}): String =
        admin().topic(name).create(configure)

    /** Cancels the subscription identified by [subscriptionArn]. */
    suspend fun unsubscribe(subscriptionArn: String) {
        client.unsubscribe { this.subscriptionArn = subscriptionArn }
    }
}
