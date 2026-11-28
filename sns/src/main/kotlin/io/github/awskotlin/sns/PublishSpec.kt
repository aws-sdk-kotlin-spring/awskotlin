package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import aws.sdk.kotlin.services.sns.model.PublishResponse
import aws.sdk.kotlin.services.sns.publish

/**
 * Configuration receiver for [TopicOperations.publish]. Options are set as properties inside
 * the publish configuration lambda; the internal terminal [execute] sends the request.
 * SDK exceptions are propagated unchanged.
 */
class PublishSpec internal constructor(
    private val client: SnsClient,
    private val topicArn: String,
    private val message: String,
) {
    /** The message subject. */
    var subject: String? = null

    /** The message structure, for example `json` for per-protocol payloads. */
    var messageStructure: String? = null

    /** The message attributes. */
    var messageAttributes: Map<String, MessageAttributeValue>? = null

    internal suspend fun execute(): PublishResponse = client.publish {
        topicArn = this@PublishSpec.topicArn
        this.message = this@PublishSpec.message
        this.subject = this@PublishSpec.subject
        this.messageStructure = this@PublishSpec.messageStructure
        this.messageAttributes = this@PublishSpec.messageAttributes
    }
}
