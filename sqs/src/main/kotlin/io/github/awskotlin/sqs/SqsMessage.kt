package io.github.awskotlin.sqs

import io.github.awskotlin.model.Header

/**
 * A received SQS message with its converted [payload] and the raw SDK metadata.
 *
 * [receiptHandle] is required to [QueueOperations.acknowledge] or
 * [QueueOperations.reject] the message in manual acknowledgement mode.
 * [messageAttributes] are user headers. [attributes] are SQS system attributes.
 */
data class SqsMessage<T>(
    val payload: T,
    val messageId: String,
    val receiptHandle: String,
    val body: String,
    val attributes: Map<String, String>,
    val messageAttributes: Map<String, Header>
)
