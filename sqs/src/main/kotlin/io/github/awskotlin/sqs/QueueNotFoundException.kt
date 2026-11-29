package io.github.awskotlin.sqs

import io.github.awskotlin.common.ResourceNotFoundException

/** The queue name or URL could not be resolved to an existing queue. */
class QueueNotFoundException(queueNameOrUrl: String, cause: Throwable? = null) :
    ResourceNotFoundException("Queue not found: $queueNameOrUrl", cause)
