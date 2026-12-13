package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.createQueue
import aws.sdk.kotlin.services.sqs.getQueueAttributes
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.setQueueAttributes

/**
 * Creates [topic] and [queue], grants the topic permission to send to the queue, and
 * subscribes the queue to the topic. Standard queues only.
 *
 * Call this from application startup during bean initialization, before any `@SqsListener`
 * container resolves queue URLs. Spring does not provision the bridge.
 *
 * Idempotent on restart: CreateTopic, CreateQueue and Subscribe are idempotent and the queue
 * policy is overwritten. The policy grants `sqs:SendMessage` to `sns.amazonaws.com` scoped to
 * this topic via an `aws:SourceArn` condition.
 *
 * With [rawMessageDelivery] `false` (the default) the queue receives the SNS JSON envelope,
 * convertible to [SnsNotification] via [NotificationMessageConverter]; with `true` it receives
 * the published body unchanged.
 */
suspend fun initializeFanOut(
    sns: SnsTemplate,
    sqsClient: SqsClient,
    topic: String,
    queue: String,
    rawMessageDelivery: Boolean = false
) {
    val topicArn = sns.createTopic(topic)
    val queueUrl = sqsClient.createQueue { queueName = queue }.queueUrl
        ?: throw SnsClientException(
            SnsClientException.Code.RESPONSE,
            "CreateQueue returned no queueUrl for $queue"
        )
    val queueArn = sqsClient.getQueueAttributes {
        this.queueUrl = queueUrl
        attributeNames = listOf(QueueAttributeName.QueueArn)
    }.attributes?.get(QueueAttributeName.QueueArn)
        ?: throw SnsClientException(
            SnsClientException.Code.RESPONSE,
            "GetQueueAttributes returned no QueueArn for $queueUrl"
        )
    sqsClient.setQueueAttributes {
        this.queueUrl = queueUrl
        attributes = mapOf(QueueAttributeName.Policy to fanOutSendPolicy(topicArn, queueArn))
    }
    sns.topic(topicArn).subscribe("sqs", queueArn, rawMessageDelivery)
}

internal fun fanOutSendPolicy(topicArn: String, queueArn: String): String =
    """
    {
      "Version": "2012-10-17",
      "Statement": [{
        "Effect": "Allow",
        "Principal": {"Service": "sns.amazonaws.com"},
        "Action": "sqs:SendMessage",
        "Resource": "$queueArn",
        "Condition": {"ArnEquals": {"aws:SourceArn": "$topicArn"}}
      }]
    }
    """.trimIndent()
