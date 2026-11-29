package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic

/**
 * Topic-scoped SNS operations. Created via [SnsTemplate.topic].
 *
 * The topic selector (name or ARN) is resolved lazily on the first terminal.
 * [publish] and [subscribe] are direct suspend terminals that accept an optional
 * trailing configuration lambda for rich options. All operations propagate SDK
 * exceptions unchanged; an unresolvable topic name throws
 * [SnsTopicNotFoundException].
 */
class TopicOperations internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String,
) {
    /**
     * Publishes [message] to the topic; options are set by calling the option methods in
     * the optional trailing [configure] lambda ([PublishSpec] receiver). A direct suspend
     * terminal that returns the publish result.
     */
    suspend fun publish(message: String, configure: PublishSpec.() -> Unit = {},): PublishResult =
        PublishSpec(client, topicResolver, topicNameOrArn, message).apply(configure).execute()

    /**
     * Subscribes [endpoint] using [protocol] (for example `email`, `sqs`, `https`); options
     * are set by calling the option methods in the optional trailing [configure] lambda
     * ([SubscribeSpec] receiver). A direct suspend terminal that returns the subscription
     * ARN (which may be the literal `"pending confirmation"`).
     */
    suspend fun subscribe(protocol: String, endpoint: String, configure: SubscribeSpec.() -> Unit = {},): String =
        SubscribeSpec(client, topicResolver, topicNameOrArn, protocol, endpoint).apply(configure).execute()

    /** Deletes the topic. */
    suspend fun delete() {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.deleteTopic { this.topicArn = topicArn }
    }
}
