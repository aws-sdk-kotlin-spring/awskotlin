package io.github.awskotlin.model

/**
 * A payload plus the user headers shared by SQS and SNS.
 *
 * Transport metadata (receipt handle, subject, topic ARN, signature) stays on the
 * service type that owns it. [headers] are message attributes, not that metadata.
 */
data class Message<T>(val payload: T, val headers: Map<String, Header> = emptyMap())
