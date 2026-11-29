package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import aws.sdk.kotlin.services.sns.publish

/**
 * Configuration receiver for [TopicOperations.publish]. Options are set by calling the
 * option methods inside the publish configuration lambda; the internal terminal
 * [execute] sends the request. SDK exceptions are propagated unchanged.
 */
class PublishSpec internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String,
    private val message: String,
) {
    private var subject: String? = null
    private var messageStructure: String? = null
    private var messageAttributes: Map<String, MessageAttributeValue>? = null

    /** Sets the message subject. */
    fun subject(subject: String) {
        this.subject = subject
    }

    /** Sets the message structure, for example `json` for per-protocol payloads. */
    fun messageStructure(messageStructure: String) {
        this.messageStructure = messageStructure
    }

    /** Sets the message attributes. */
    fun messageAttributes(messageAttributes: Map<String, MessageAttributeValue>) {
        this.messageAttributes = messageAttributes
    }

    /** Publishes the message with the configured options. */
    internal suspend fun execute(): PublishResult {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        val response = client.publish {
            this.topicArn = topicArn
            this.message = this@PublishSpec.message
            this.subject = this@PublishSpec.subject
            this.messageStructure = this@PublishSpec.messageStructure
            this.messageAttributes = this@PublishSpec.messageAttributes
        }
        return PublishResult(
            messageId = response.messageId,
            sequenceNumber = response.sequenceNumber,
        )
    }
}
