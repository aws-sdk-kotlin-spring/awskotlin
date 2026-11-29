package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic

/**
 * Topic-scoped SNS operations. Created via [SnsTemplate.topic].
 *
 * The topic selector (name or ARN) is resolved lazily on the first terminal.
 * [publish] and [subscribe] return accumulating specs whose options are chained
 * methods; their `send()` terminals perform the request. All operations propagate
 * SDK exceptions unchanged; an unresolvable topic name throws
 * [SnsTopicNotFoundException].
 */
class TopicOperations internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String,
) {
    /** Returns accumulating options for publishing [message] to the topic. No request is made until [PublishSpec.send]. */
    fun publish(message: String): PublishSpec = PublishSpec(client, topicResolver, topicNameOrArn, message)

    /**
     * Returns accumulating options for subscribing [endpoint] using [protocol] (for example
     * `email`, `sqs`, `https`). No request is made until [SubscribeSpec.send].
     */
    fun subscribe(protocol: String, endpoint: String): SubscribeSpec =
        SubscribeSpec(client, topicResolver, topicNameOrArn, protocol, endpoint)

    /** Deletes the topic. */
    suspend fun delete() {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.deleteTopic { this.topicArn = topicArn }
    }
}
