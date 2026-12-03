package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic
import aws.sdk.kotlin.services.sns.getTopicAttributes
import aws.sdk.kotlin.services.sns.model.NotFoundException
import aws.sdk.kotlin.services.sns.model.SnsException as SdkSnsException

/**
 * Topic-scoped SNS operations. Created via [SnsTemplate.topic].
 *
 * The topic selector (name or ARN) is resolved lazily on the first terminal that needs an
 * ARN. [create] and [exists] follow the same resource pattern as SQS queues and S3 buckets:
 * [create] accepts an optional trailing configuration lambda; [exists] maps not-found to
 * `false` and wraps other SDK failures as [SnsClientException].
 *
 * [publish] and [subscribe] are direct suspend terminals that accept an optional trailing
 * configuration lambda for rich options. An unresolvable topic name throws
 * [SnsClientException] with [SnsClientException.Code.NOT_FOUND].
 */
class TopicOperations internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String
) {
    /**
     * Creates this topic; options are set by calling the option methods in the optional
     * trailing [configure] lambda ([CreateTopicSpec] receiver). A direct suspend terminal
     * that returns the topic ARN. Creation is idempotent for an existing topic name.
     *
     * The selector passed to [SnsTemplate.topic] is used as the topic name (ARNs are not
     * valid CreateTopic names).
     */
    suspend fun create(configure: CreateTopicSpec.() -> Unit = {}): String =
        CreateTopicSpec(client, topicNameOrArn).apply(configure).execute()

    /**
     * Publishes [message] to the topic; the commonly-used [subject] is a direct parameter,
     * and the remaining options are set by calling the option methods in the optional
     * trailing [configure] lambda ([PublishSpec] receiver). A direct suspend terminal that
     * returns the publish result.
     */
    suspend fun publish(
        message: String,
        subject: String? = null,
        configure: PublishSpec.() -> Unit = {}
    ): PublishResult = PublishSpec(client, topicResolver, topicNameOrArn, message, subject).apply(configure).execute()

    /**
     * Subscribes [endpoint] using [protocol] (for example `email`, `sqs`, `https`); the
     * commonly-used [rawMessageDelivery] (SNS -> SQS fan-out) is a direct parameter, and
     * the remaining options are set by calling the option methods in the optional trailing
     * [configure] lambda ([SubscribeSpec] receiver). A direct suspend terminal that returns
     * the subscription ARN (which may be the literal `"pending confirmation"`).
     */
    suspend fun subscribe(
        protocol: String,
        endpoint: String,
        rawMessageDelivery: Boolean? = null,
        configure: SubscribeSpec.() -> Unit = {}
    ): String = SubscribeSpec(client, topicResolver, topicNameOrArn, protocol, endpoint, rawMessageDelivery)
        .apply(configure)
        .execute()

    /**
     * Returns `true` when the topic exists and is accessible.
     *
     * Unresolvable topic names ([SnsClientException.Code.NOT_FOUND]) and the SDK's modeled
     * [NotFoundException] from `GetTopicAttributes` map to `false`; other [SdkSnsException]s
     * become [SnsClientException.Code.OPERATION]. A [NotFoundException] also invalidates any
     * cached name→ARN entry for this selector.
     */
    suspend fun exists(): Boolean = try {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.getTopicAttributes { this.topicArn = topicArn }
        true
    } catch (e: SnsClientException) {
        if (e.code == SnsClientException.Code.NOT_FOUND) false else throw e
    } catch (e: NotFoundException) {
        topicResolver.invalidate(topicNameOrArn)
        false
    } catch (e: SdkSnsException) {
        throw SnsClientException(
            SnsClientException.Code.OPERATION,
            "Failed to check whether topic $topicNameOrArn exists",
            e
        )
    }

    /** Deletes the topic. */
    suspend fun delete() {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.deleteTopic { this.topicArn = topicArn }
    }
}
