package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.publish
import io.github.awskotlin.model.Header
import io.github.awskotlin.model.MessageConversionException
import io.github.awskotlin.model.MessageConverter

/**
 * Configuration receiver for [TopicOperations.publish]. The commonly-used subject is a
 * direct parameter on [TopicOperations.publish]; the remaining options are set by calling
 * the option methods inside the publish configuration lambda. The internal terminal
 * [execute] sends the request. SDK exceptions are propagated unchanged.
 * [MessageConversionException] from the payload converter becomes [SnsClientException]
 * with [SnsClientException.Code.CONVERSION].
 */
class PublishSpec internal constructor(
    private val client: SnsClient,
    private val topicResolver: TopicResolver,
    private val converter: MessageConverter,
    private val topicNameOrArn: String,
    private val payload: Any,
    private val subject: String?
) {
    private var messageStructure: String? = null
    private var messageAttributes: Map<String, Header>? = null
    private var messageGroupId: String? = null
    private var messageDeduplicationId: String? = null

    /** Sets the message structure, for example `json` for per-protocol payloads. */
    fun messageStructure(messageStructure: String) {
        this.messageStructure = messageStructure
    }

    /** Sets the message attributes. */
    fun messageAttributes(messageAttributes: Map<String, Header>) {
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

    /** Publishes the message with the configured options. */
    internal suspend fun execute(): PublishResult {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        val body = try {
            converter.toBody(payload)
        } catch (e: MessageConversionException) {
            throw SnsClientException(
                SnsClientException.Code.CONVERSION,
                e.message ?: "Failed to serialize payload of type ${payload.javaClass.name} to a message body",
                e
            )
        }
        val response = client.publish {
            this.topicArn = topicArn
            this.message = body
            this.subject = this@PublishSpec.subject
            this.messageStructure = this@PublishSpec.messageStructure
            this.messageAttributes = this@PublishSpec.messageAttributes?.toSnsAttributes()
            this.messageGroupId = this@PublishSpec.messageGroupId
            this.messageDeduplicationId = this@PublishSpec.messageDeduplicationId
        }
        return PublishResult(
            messageId = response.messageId,
            sequenceNumber = response.sequenceNumber
        )
    }
}
