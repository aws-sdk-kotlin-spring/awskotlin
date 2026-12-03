package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import aws.sdk.kotlin.services.sns.publish

/**
 * Configuration receiver for [TopicOperations.publish]. The commonly-used subject is a
 * direct parameter on [TopicOperations.publish]; the remaining options are set by calling
 * the option methods inside the publish configuration lambda. The internal terminal
 * [execute] sends the request. SDK exceptions are propagated unchanged.
 */
class PublishSpec internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String,
    private val message: String,
    private val subject: String?
) {
    private var messageStructure: String? = null
    private var messageAttributes: Map<String, MessageAttributeValue>? = null
    private var messageGroupId: String? = null
    private var messageDeduplicationId: String? = null

    /** Sets the message structure, for example `json` for per-protocol payloads. */
    fun messageStructure(messageStructure: String) {
        this.messageStructure = messageStructure
    }

    /** Sets the message attributes. */
    fun messageAttributes(messageAttributes: Map<String, MessageAttributeValue>) {
        this.messageAttributes = messageAttributes
    }

    /** Sets the FIFO message group id. */
    fun messageGroupId(messageGroupId: String) {
        this.messageGroupId = messageGroupId
    }

    /** Sets the FIFO message deduplication id. */
    fun messageDeduplicationId(messageDeduplicationId: String) {
        this.messageDeduplicationId = messageDeduplicationId
    }

    internal fun applyNotification(notification: PublishNotification) {
        messageStructure = notification.messageStructure
        messageAttributes = notification.messageAttributes.takeIf { it.isNotEmpty() }
        messageGroupId = notification.messageGroupId
        messageDeduplicationId = notification.messageDeduplicationId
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
            this.messageGroupId = this@PublishSpec.messageGroupId
            this.messageDeduplicationId = this@PublishSpec.messageDeduplicationId
        }
        return PublishResult(
            messageId = response.messageId,
            sequenceNumber = response.sequenceNumber
        )
    }
}
