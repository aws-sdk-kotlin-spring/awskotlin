package io.github.awskotlin.sqs

/** The queue name or URL could not be resolved to an existing queue. */
class QueueNotFoundException(queueNameOrUrl: String, cause: Throwable? = null) :
    SqsClientException("Queue not found: $queueNameOrUrl", cause)
