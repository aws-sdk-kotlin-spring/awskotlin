package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import io.github.awskotlin.model.MessageConverter

/**
 * Topic-scoped SNS operations for runtime publish / subscribe. Obtained via
 * [SnsTemplate.topic].
 *
 * Topic create / exists / delete live on [SnsTemplate.createTopic],
 * [SnsTemplate.topicExists], and [SnsTemplate.deleteTopic].
 *
 * The topic selector (name or ARN) is resolved lazily on the first terminal that needs an
 * ARN. An unresolvable topic name throws [SnsClientException] with
 * [SnsClientException.Code.NOT_FOUND].
 */
interface TopicOperations {
    /**
     * Publishes [payload] to the topic; the commonly-used [subject] is a direct parameter,
     * and the remaining options are set by calling the option methods in the optional
     * trailing [configure] lambda ([PublishSpec] receiver). A [String] payload is sent
     * unchanged. Any other payload is serialized by the template [MessageConverter].
     */
    suspend fun publish(payload: Any, subject: String? = null, configure: PublishSpec.() -> Unit = {}): PublishResult

    /**
     * Subscribes [endpoint] using [protocol] (for example `email`, `sqs`, `https`); the
     * commonly-used [rawMessageDelivery] (SNS -> SQS fan-out) is a direct parameter, and
     * the remaining options are set by calling the option methods in the optional trailing
     * [configure] lambda ([SubscribeSpec] receiver).
     */
    suspend fun subscribe(
        protocol: String,
        endpoint: String,
        rawMessageDelivery: Boolean? = null,
        configure: SubscribeSpec.() -> Unit = {}
    ): String
}

/**
 * Default [TopicOperations] backed by [SnsClient] and [TopicResolver].
 */
internal class DefaultTopicOperations(
    private val client: SnsClient,
    private val topicResolver: TopicResolver,
    private val converter: MessageConverter,
    private val topicNameOrArn: String
) : TopicOperations {
    override suspend fun publish(payload: Any, subject: String?, configure: PublishSpec.() -> Unit): PublishResult =
        PublishSpec(client, topicResolver, converter, topicNameOrArn, payload, subject).apply(configure).execute()

    override suspend fun subscribe(
        protocol: String,
        endpoint: String,
        rawMessageDelivery: Boolean?,
        configure: SubscribeSpec.() -> Unit
    ): String = SubscribeSpec(client, topicResolver, topicNameOrArn, protocol, endpoint, rawMessageDelivery)
        .apply(configure)
        .execute()
}
