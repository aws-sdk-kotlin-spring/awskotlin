package io.github.awskotlin.sqs

/** Result of sending a message via [QueueOperations.send] or [QueueOperations.sendBatch]. */
data class SendResult(
    /** The message id assigned by SQS. */
    val messageId: String?,
    /** The sequence number, present only for FIFO queues. */
    val sequenceNumber: String?
)
