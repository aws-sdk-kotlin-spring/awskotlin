package io.github.awskotlin.sqs

/**
 * Base error for SQS template operations.
 *
 * Template-raised errors extend this type: [QueueNotFoundException] for resolution
 * failures, [MessageConversionException] for payload conversion failures, and this
 * base itself for validation failures and SDK anomalies. The SDK's modeled errors
 * are mapped to these types with the original cause preserved, except where the
 * SDK exception propagates unchanged.
 */
open class SqsClientException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
