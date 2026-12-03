package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.createTopic
import aws.sdk.kotlin.services.sns.model.SnsException as SdkSnsException

/**
 * Configuration receiver for [TopicAdminOperations.create] / [SnsTemplate.createTopic].
 * Options are set by calling the option methods inside the create configuration lambda;
 * the internal terminal [execute] creates the topic and returns its ARN. Creation is
 * idempotent for an existing topic name. Modeled SDK errors are mapped to
 * [SnsClientException].
 */
class CreateTopicSpec internal constructor(private val client: SnsClient, private val name: String) {
    private var attributes: Map<String, String>? = null

    /** Sets topic attributes sent with the create request (for example `FifoTopic` to `true`). */
    fun attributes(attributes: Map<String, String>) {
        this.attributes = attributes
    }

    /**
     * Creates the topic with the configured options.
     *
     * @throws SnsClientException if the create response carries no topic ARN, or when the
     * SDK reports a modeled failure.
     */
    internal suspend fun execute(): String {
        val response = try {
            client.createTopic {
                name = this@CreateTopicSpec.name
                this@CreateTopicSpec.attributes?.let { this.attributes = it }
            }
        } catch (e: SdkSnsException) {
            throw SnsClientException(
                SnsClientException.Code.OPERATION,
                "Failed to create topic $name",
                e
            )
        }
        return response.topicArn ?: throw SnsClientException(
            SnsClientException.Code.RESPONSE,
            "CreateTopic returned no topicArn for $name"
        )
    }
}
