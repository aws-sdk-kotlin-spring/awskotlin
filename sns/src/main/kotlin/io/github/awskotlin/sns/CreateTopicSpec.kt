package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.createTopic
import aws.sdk.kotlin.services.sns.model.CreateTopicResponse

/**
 * Configuration receiver for [SnsTemplate.createTopic]. Options are set as properties inside
 * the create configuration lambda; the internal terminal [execute] creates the topic and
 * returns the topic ARN in [CreateTopicResponse.topicArn]. Creation is idempotent for an
 * existing topic name. SDK exceptions propagate unchanged.
 */
class CreateTopicSpec internal constructor(private val client: SnsClient, private val name: String,) {
    /** Topic attributes sent with the create request (for example `FifoTopic` to `true`). */
    var attributes: Map<String, String>? = null

    internal suspend fun execute(): CreateTopicResponse = client.createTopic {
        name = this@CreateTopicSpec.name
        this@CreateTopicSpec.attributes?.let { this.attributes = it }
    }
}
