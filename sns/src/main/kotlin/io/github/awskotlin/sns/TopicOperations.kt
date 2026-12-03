package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic
import aws.sdk.kotlin.services.sns.getTopicAttributes
import aws.sdk.kotlin.services.sns.model.NotFoundException

/**
 * Topic-scoped SNS operations. Obtained via [SnsOperations.topic].
 *
 * The topic selector (name or ARN) is resolved lazily on the first terminal that needs an
 * ARN. [publish] and [subscribe] are direct suspend terminals that accept an optional
 * trailing configuration lambda for rich options. An unresolvable topic name throws
 * [SnsClientException] with [SnsClientException.Code.NOT_FOUND].
 */
interface TopicOperations {
    /**
     * Publishes [message] to the topic; the commonly-used [subject] is a direct parameter,
     * and the remaining options are set by calling the option methods in the optional
     * trailing [configure] lambda ([PublishSpec] receiver).
     */
    suspend fun publish(message: String, subject: String? = null, configure: PublishSpec.() -> Unit = {}): PublishResult

    /**
     * Publishes [notification], applying its subject, FIFO ids, attributes, and message
     * structure. Additional options may still be set in [configure] (later values win for
     * overlapping fields set again in the lambda).
     */
    suspend fun publish(notification: PublishNotification, configure: PublishSpec.() -> Unit = {}): PublishResult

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

    /** Returns true when the topic exists and is reachable; false when it cannot be resolved. */
    suspend fun exists(): Boolean

    /** Deletes the topic. */
    suspend fun delete()
}

/**
 * Default [TopicOperations] backed by [SnsClient] and [SnsTopicResolver].
 */
class DefaultTopicOperations internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String
) : TopicOperations {
    override suspend fun publish(message: String, subject: String?, configure: PublishSpec.() -> Unit): PublishResult =
        PublishSpec(client, topicResolver, topicNameOrArn, message, subject).apply(configure).execute()

    override suspend fun publish(notification: PublishNotification, configure: PublishSpec.() -> Unit): PublishResult =
        PublishSpec(
            client,
            topicResolver,
            topicNameOrArn,
            notification.message,
            notification.subject
        ).apply {
            applyNotification(notification)
            configure()
        }.execute()

    override suspend fun subscribe(
        protocol: String,
        endpoint: String,
        rawMessageDelivery: Boolean?,
        configure: SubscribeSpec.() -> Unit
    ): String = SubscribeSpec(client, topicResolver, topicNameOrArn, protocol, endpoint, rawMessageDelivery)
        .apply(configure)
        .execute()

    override suspend fun exists(): Boolean = try {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.getTopicAttributes { this.topicArn = topicArn }
        true
    } catch (e: SnsClientException) {
        if (e.code == SnsClientException.Code.NOT_FOUND) false else throw e
    } catch (_: NotFoundException) {
        false
    }

    override suspend fun delete() {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.deleteTopic { this.topicArn = topicArn }
    }
}
