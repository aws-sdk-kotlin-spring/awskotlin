package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.deleteTopic
import aws.sdk.kotlin.services.sns.getTopicAttributes
import aws.sdk.kotlin.services.sns.model.NotFoundException
import aws.sdk.kotlin.services.sns.model.SnsException as SdkSnsException

/**
 * Administrative SNS operations (create / exists / delete topic).
 *
 * Prefer CLI / console / IaC in production. Obtained via [SnsTemplate.admin].
 * Runtime publish/subscribe stay on [SnsTemplate.topic].
 *
 * Spring Cloud AWS exposes `topicExists` on `SnsOperations` but not create-topic; SQS create
 * is kept off `SqsTemplate` entirely. This library groups resource admin under
 * [SnsTemplate.admin] for all three services.
 */
class SnsAdmin internal constructor(private val client: SnsClient, private val topicResolver: SnsTopicResolver) {
    /** Returns admin operations for [topicNameOrArn]. No request is made. */
    fun topic(topicNameOrArn: String): TopicAdminOperations =
        TopicAdminOperations(client, topicResolver, topicNameOrArn)
}

/**
 * Topic-scoped admin operations: create, exists, delete.
 */
class TopicAdminOperations internal constructor(
    private val client: SnsClient,
    private val topicResolver: SnsTopicResolver,
    private val topicNameOrArn: String
) {
    /**
     * Creates this topic; options via [configure] ([CreateTopicSpec]). Idempotent for an
     * existing name. The selector is used as the CreateTopic name (not an ARN).
     */
    suspend fun create(configure: CreateTopicSpec.() -> Unit = {}): String =
        CreateTopicSpec(client, topicNameOrArn).apply(configure).execute()

    /**
     * Returns `true` when the topic exists.
     * Unresolvable names and modeled [NotFoundException] map to `false`; other SDK failures
     * become [SnsClientException.Code.OPERATION]. Stale cache entries are invalidated on
     * [NotFoundException].
     */
    suspend fun exists(): Boolean = try {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        client.getTopicAttributes { this.topicArn = topicArn }
        true
    } catch (e: SnsClientException) {
        if (e.code == SnsClientException.Code.NOT_FOUND) false else throw e
    } catch (e: NotFoundException) {
        topicResolver.invalidate(topicNameOrArn)
        false
    } catch (e: SdkSnsException) {
        throw SnsClientException(
            SnsClientException.Code.OPERATION,
            "Failed to check whether topic $topicNameOrArn exists",
            e
        )
    }

    /** Deletes the topic. */
    suspend fun delete() {
        val topicArn = topicResolver.resolve(topicNameOrArn)
        try {
            client.deleteTopic { this.topicArn = topicArn }
        } catch (e: NotFoundException) {
            topicResolver.invalidate(topicNameOrArn)
            throw SnsClientException(
                SnsClientException.Code.NOT_FOUND,
                "Topic not found: $topicNameOrArn",
                e
            )
        } catch (e: SdkSnsException) {
            throw SnsClientException(
                SnsClientException.Code.OPERATION,
                "Failed to delete topic $topicNameOrArn",
                e
            )
        }
    }
}
