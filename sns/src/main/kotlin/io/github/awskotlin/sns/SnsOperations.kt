package io.github.awskotlin.sns

/**
 * High-level SNS operations entry point.
 *
 * [SnsTemplate] is the default implementation. Prefer this interface in application
 * code and tests that should not depend on the concrete template.
 *
 * Runtime publish / subscribe: [topic]. Administrative create / exists / delete:
 * [createTopic], [topicExists], [deleteTopic].
 */
interface SnsOperations {
    /** Returns operations scoped to the topic identified by [topicNameOrArn]. */
    fun topic(topicNameOrArn: String): TopicOperations

    /**
     * Creates a topic named [name]; options are set by calling the option methods in the
     * optional trailing [configure] lambda. Returns the topic ARN. Creation is idempotent.
     */
    suspend fun createTopic(name: String, configure: CreateTopicSpec.() -> Unit = {}): String

    /** Returns `true` when the topic identified by [topicNameOrArn] exists. */
    suspend fun topicExists(topicNameOrArn: String): Boolean

    /** Deletes the topic identified by [topicNameOrArn]. */
    suspend fun deleteTopic(topicNameOrArn: String)

    /** Cancels the subscription identified by [subscriptionArn]. */
    suspend fun unsubscribe(subscriptionArn: String)
}
