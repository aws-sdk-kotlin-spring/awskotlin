package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.CreateTopicResponse
import aws.sdk.kotlin.services.sns.model.UnsubscribeResponse
import aws.sdk.kotlin.services.sns.unsubscribe

/**
 * Entry point for fluent SNS operations backed by the AWS SDK for Kotlin [SnsClient].
 *
 * Obtain topic-scoped operations with [topic]. The selector accepts a topic ARN only;
 * no implicit topic creation or name resolution is performed.
 */
class SnsTemplate(private val client: SnsClient) {
    /** Returns operations scoped to the topic identified by [topicArn]. No request is made. */
    fun topic(topicArn: String): TopicOperations = TopicOperations(client, topicArn)

    /**
     * Creates a topic named [name]; options are set as properties in the optional [configure]
     * lambda ([CreateTopicSpec] receiver). A direct suspend terminal returning the create
     * response with the topic ARN. Creation is idempotent.
     */
    suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit = {}): CreateTopicResponse =
        CreateTopicSpec(client, name).apply(configure).execute()

    /** Cancels the subscription identified by [subscriptionArn]. */
    suspend fun unsubscribe(subscriptionArn: String): UnsubscribeResponse = client.unsubscribe {
        this.subscriptionArn = subscriptionArn
    }
}
