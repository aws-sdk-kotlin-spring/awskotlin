package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.model.MessageAttributeValue

/**
 * Outbound SNS publish payload: message body plus optional subject, FIFO ids, attributes,
 * and message structure.
 *
 * Use with [TopicOperations.publish] when you prefer a single value over
 * `publish(message, subject) { ... }`.
 */
data class PublishNotification(
    /** Message body published to subscribers. */
    val message: String,
    /** Optional subject. */
    val subject: String? = null,
    /** FIFO message group id. */
    val messageGroupId: String? = null,
    /** FIFO message deduplication id. */
    val messageDeduplicationId: String? = null,
    /** SNS message attributes. */
    val messageAttributes: Map<String, MessageAttributeValue> = emptyMap(),
    /** Message structure (for example `json` for per-protocol payloads). */
    val messageStructure: String? = null
)
