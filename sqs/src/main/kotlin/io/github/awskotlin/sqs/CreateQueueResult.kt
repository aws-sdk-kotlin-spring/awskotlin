package io.github.awskotlin.sqs

/** Result of creating a queue via [SqsTemplate.createQueue]. */
data class CreateQueueResult(
    /** The URL of the created queue. */
    val queueUrl: String,
)
