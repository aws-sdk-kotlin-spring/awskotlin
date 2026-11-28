package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic
import aws.sdk.kotlin.services.sns.model.DeleteTopicResponse
import aws.sdk.kotlin.services.sns.model.PublishResponse
import aws.sdk.kotlin.services.sns.model.SubscribeResponse

/**
 * Topic-scoped SNS operations. Created via [SnsTemplate.topic].
 *
 * [publish] and [subscribe] are direct suspend terminals that accept an optional trailing
 * configuration lambda for rich options. All operations propagate SDK exceptions unchanged.
 */
class TopicOperations internal constructor(private val client: SnsClient, private val topicArn: String,) {
    /**
     * Publishes [message] to the topic; options are set as properties in the optional
     * [configure] lambda ([PublishSpec] receiver).
     */
    suspend fun publish(message: String, configure: PublishSpec.() -> Unit = {}): PublishResponse =
        PublishSpec(client, topicArn, message).apply(configure).execute()

    /**
     * Subscribes [endpoint] using [protocol] (for example `email`, `sqs`, `https`); options
     * are set as properties in the optional [configure] lambda ([SubscribeSpec] receiver).
     */
    suspend fun subscribe(
        protocol: String,
        endpoint: String,
        configure: SubscribeSpec.() -> Unit = {},
    ): SubscribeResponse = SubscribeSpec(client, topicArn, protocol, endpoint).apply(configure).execute()

    /** Deletes the topic. */
    suspend fun delete(): DeleteTopicResponse = client.deleteTopic {
        topicArn = this@TopicOperations.topicArn
    }
}
