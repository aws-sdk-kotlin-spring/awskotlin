package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.setSubscriptionAttributes
import aws.sdk.kotlin.services.sns.subscribe

/**
 * Configuration receiver for [TopicOperations.subscribe]. Options are set by calling the
 * option methods inside the subscribe configuration lambda; the internal terminal
 * [execute] sends the request. SDK exceptions are propagated unchanged.
 */
class SubscribeSpec internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String,
    private val protocol: String,
    private val endpoint: String,
) {
    private var rawMessageDelivery: Boolean? = null
    private var attributes: Map<String, String>? = null
    private var returnSubscriptionArn: Boolean? = null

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
    fun rawMessageDelivery(enabled: Boolean = true) {
        rawMessageDelivery = enabled
    }

    /** Sets subscription attributes sent with the subscribe request. */
    fun attributes(attributes: Map<String, String>) {
        this.attributes = attributes
    }

    /** Controls whether the subscribe response returns the subscription ARN immediately. */
    fun returnSubscriptionArn(returnArn: Boolean) {
        returnSubscriptionArn = returnArn
    }

    /**
     * Subscribes the endpoint and, when [rawMessageDelivery] was set, updates the
     * subscription's `RawMessageDelivery` attribute in a second request.
     *
     * @throws IllegalStateException if the subscribe response carries no subscription ARN.
     */
    internal suspend fun execute(): String {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        val response = client.subscribe {
            this.topicArn = topicArn
            this.protocol = this@SubscribeSpec.protocol
            this.endpoint = this@SubscribeSpec.endpoint
            this@SubscribeSpec.attributes?.let { this.attributes = it }
            this@SubscribeSpec.returnSubscriptionArn?.let { this.returnSubscriptionArn = it }
        }
        val subArn = response.subscriptionArn
            ?: throw IllegalStateException(
                "SNS subscribe for endpoint $endpoint returned no subscriptionArn"
            )
        val rawDelivery = rawMessageDelivery
        if (rawDelivery != null) {
            client.setSubscriptionAttributes {
                subscriptionArn = subArn
                attributeName = "RawMessageDelivery"
                attributeValue = rawDelivery.toString()
            }
        }
        return subArn
    }
}
