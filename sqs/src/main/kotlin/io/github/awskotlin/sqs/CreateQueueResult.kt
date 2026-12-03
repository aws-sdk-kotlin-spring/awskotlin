package io.github.awskotlin.sqs

/** Result of creating a queue via [QueueAdminOperations.create]. */
data class CreateQueueResult(
    /** The URL of the created queue. */
    val queueUrl: String
)
