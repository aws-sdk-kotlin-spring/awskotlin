package io.github.awskotlin.sns

/** Result of publishing a message via [TopicOperations.publish]. */
data class PublishResult(
    /** The message id assigned by SNS. */
    val messageId: String?,
    /** The sequence number, present only for FIFO topics. */
    val sequenceNumber: String?,
)
