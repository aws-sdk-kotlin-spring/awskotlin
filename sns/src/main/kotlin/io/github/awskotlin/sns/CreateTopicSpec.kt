package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.createTopic

/**
 * Accumulating options for a topic creation created by [SnsTemplate.createTopic]. Options
 * are chained methods; the suspend terminal [send] creates the topic and returns its ARN.
 * Creation is idempotent for an existing topic name. SDK exceptions propagate unchanged.
 */
class CreateTopicSpec internal constructor(private val client: SnsClient, private val name: String,) {
    private var attributes: Map<String, String>? = null

    /** Sets topic attributes sent with the create request (for example `FifoTopic` to `true`). */
    fun attributes(attributes: Map<String, String>): CreateTopicSpec = apply { this.attributes = attributes }

    /**
     * Creates the topic with the configured options.
     *
     * @throws IllegalStateException if the create response carries no topic ARN.
     */
    suspend fun send(): String {
        val response = client.createTopic {
            name = this@CreateTopicSpec.name
            this@CreateTopicSpec.attributes?.let { this.attributes = it }
        }
        return response.topicArn ?: throw IllegalStateException("CreateTopic returned no topicArn for $name")
    }
}
