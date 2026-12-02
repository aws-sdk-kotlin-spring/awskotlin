package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.createTopic

/**
 * Configuration receiver for [SnsTemplate.createTopic]. Options are set by calling the
 * option methods inside the create configuration lambda; the internal terminal
 * [execute] creates the topic and returns its ARN. Creation is idempotent for an
 * existing topic name. SDK exceptions propagate unchanged.
 */
class CreateTopicSpec internal constructor(private val client: SnsClient, private val name: String,) {
    private var attributes: Map<String, String>? = null

    /** Sets topic attributes sent with the create request (for example `FifoTopic` to `true`). */
    fun attributes(attributes: Map<String, String>) {
        this.attributes = attributes
    }

    /**
     * Creates the topic with the configured options.
     *
     * @throws SnsClientException if the create response carries no topic ARN.
     */
    internal suspend fun execute(): String {
        val response = client.createTopic {
            name = this@CreateTopicSpec.name
            this@CreateTopicSpec.attributes?.let { this.attributes = it }
        }
        return response.topicArn ?: throw SnsClientException(
            SnsClientException.Code.RESPONSE,
            "CreateTopic returned no topicArn for $name",
        )
    }
}
