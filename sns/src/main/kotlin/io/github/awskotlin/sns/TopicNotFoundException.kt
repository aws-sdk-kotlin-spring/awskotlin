package io.github.awskotlin.sns

/** The topic name or ARN could not be resolved to an existing topic. */
class TopicNotFoundException(topicNameOrArn: String, cause: Throwable? = null) :
    SnsClientException("Topic not found: $topicNameOrArn", cause)
