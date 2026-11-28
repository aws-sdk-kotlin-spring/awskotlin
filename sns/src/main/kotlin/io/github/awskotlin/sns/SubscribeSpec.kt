package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.SubscribeResponse
import aws.sdk.kotlin.services.sns.setSubscriptionAttributes
import aws.sdk.kotlin.services.sns.subscribe

/**
 * Configuration receiver for [TopicOperations.subscribe]. Options are set as properties inside
 * the subscribe configuration lambda; the internal terminal [execute] sends the request.
 * SDK exceptions are propagated unchanged.
 */
class SubscribeSpec internal constructor(
    private val client: SnsClient,
    private val topicArn: String,
    private val protocol: String,
    private val endpoint: String,
) {
    /**
     * Sets the subscription's `RawMessageDelivery` attribute after subscribing, for
     * SNS -> SQS fan-out. When unset, the attribute is not touched.
     *
     * With `false` (the SNS default), SQS listeners receive the SNS JSON envelope as a
     * String body and can call [SnsNotificationParser.parse] to obtain an [SnsNotification].
     * With `true`, the envelope is bypassed and the queue receives the published message
     * body unchanged.
     *
     * The queue must exist and its policy must allow the topic to send messages to it
     * (`sqs:SendMessage` with an `aws:SourceArn` condition on this topic).
     */
    var rawMessageDelivery: Boolean? = null

    /** Subscription attributes sent with the subscribe request. */
    var attributes: Map<String, String>? = null

    /** Controls whether the subscribe response returns the subscription ARN immediately. */
    var returnSubscriptionArn: Boolean? = null

    /**
     * Subscribes the endpoint and, when [rawMessageDelivery] was set, updates the
     * subscription's `RawMessageDelivery` attribute in a second request.
     *
     * @throws IllegalStateException if [rawMessageDelivery] was set but the subscribe
     * response carries no subscription ARN.
     */
    internal suspend fun execute(): SubscribeResponse {
        val response = client.subscribe {
            topicArn = this@SubscribeSpec.topicArn
            this.protocol = this@SubscribeSpec.protocol
            this.endpoint = this@SubscribeSpec.endpoint
            this@SubscribeSpec.attributes?.let { this.attributes = it }
            this@SubscribeSpec.returnSubscriptionArn?.let { this.returnSubscriptionArn = it }
        }
        val rawDelivery = rawMessageDelivery ?: return response
        val subArn =
            response.subscriptionArn
                ?: throw IllegalStateException(
                    "SNS subscribe for endpoint $endpoint returned no subscriptionArn; " +
                        "cannot set RawMessageDelivery"
                )
        client.setSubscriptionAttributes {
            subscriptionArn = subArn
            attributeName = "RawMessageDelivery"
            attributeValue = rawDelivery.toString()
        }
        return response
    }
}
