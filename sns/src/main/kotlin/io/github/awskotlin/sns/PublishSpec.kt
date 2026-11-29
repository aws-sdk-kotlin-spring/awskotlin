package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import aws.sdk.kotlin.services.sns.publish

/**
 * Accumulating options for a publish created by [TopicOperations.publish]. Options are
 * chained methods; the suspend terminal [send] performs the request and maps the
 * response to a [PublishResult]. SDK exceptions are propagated unchanged.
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
    fun subject(subject: String): PublishSpec = apply { this.subject = subject }

    /** Sets the message structure, for example `json` for per-protocol payloads. */
    fun messageStructure(messageStructure: String): PublishSpec = apply { this.messageStructure = messageStructure }

    /** Sets the message attributes. */
    fun messageAttributes(messageAttributes: Map<String, MessageAttributeValue>): PublishSpec = apply {
        this.messageAttributes = messageAttributes
    }

    /** Publishes the message with the configured options. */
    suspend fun send(): PublishResult {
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
