package io.github.awskotlin.sns

import io.github.awskotlin.common.ResourceNotFoundException

/** The topic name or ARN could not be resolved to an existing topic. */
class TopicNotFoundException(topicNameOrArn: String, cause: Throwable? = null) :
    ResourceNotFoundException("Topic not found: $topicNameOrArn", cause)
