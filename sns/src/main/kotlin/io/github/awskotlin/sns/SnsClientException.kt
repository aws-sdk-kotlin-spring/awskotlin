package io.github.awskotlin.sns

/**
 * Base error for SNS template operations.
 *
 * Template-raised errors extend this type: [TopicNotFoundException] for resolution
 * failures, and this base itself for SDK anomalies (a guaranteed field absent in
 * the response). SDK exceptions otherwise propagate unchanged.
 */
open class SnsClientException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
