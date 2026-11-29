package io.github.awskotlin.sns

/**
 * Base error for SNS template operations.
 *
 * Named `SnsTemplateException` (not `SnsException`) to avoid collision with the SDK's
 * [aws.sdk.kotlin.services.sns.model.SnsException].
 */
open class SnsTemplateException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** The topic name or ARN could not be resolved to an existing topic. */
class SnsTopicNotFoundException(topicNameOrArn: String, cause: Throwable? = null) :
    SnsTemplateException("Topic not found: $topicNameOrArn", cause)
