package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.createQueue
import aws.sdk.kotlin.services.sqs.getQueueAttributes
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.setQueueAttributes

/**
 * Developer-supplied descriptor of an SNS -> SQS fan-out bridge: a topic name and a queue
 * name. Declare one bean per bridge; the starter's initializer creates the topic, queue,
 * queue policy and subscription before any SQS listener container starts.
 *
 * With [rawMessageDelivery] `false` (the default) the queue receives the SNS JSON envelope,
 * parseable with [SnsNotificationParser]; with `true` it receives the published body unchanged.
 */
class SnsSqsFanOut(val topic: String, val queue: String, val rawMessageDelivery: Boolean = false,)

/** Resolved identifiers of an initialized fan-out bridge. */
class SnsSqsFanOutResult(
    val topicArn: String,
    val queueUrl: String,
    val queueArn: String,
    val subscriptionArn: String?,
)

/**
 * Creates the topic and queue, grants the topic permission to send to the queue, and
 * subscribes the queue to the topic. Standard queues only.
 *
 * Idempotent on restart: CreateTopic, CreateQueue and Subscribe are idempotent and the queue
 * policy is overwritten. The policy grants `sqs:SendMessage` to `sns.amazonaws.com` scoped to
 * this topic via an `aws:SourceArn` condition.
 */
suspend fun initializeSnsSqsFanOut(sns: SnsTemplate, sqsClient: SqsClient, fanOut: SnsSqsFanOut,): SnsSqsFanOutResult {
    val topicArn = sns.createTopic(fanOut.topic).topicArn
        ?: throw IllegalStateException("CreateTopic returned no topicArn for ${fanOut.topic}")
    val queueUrl = sqsClient.createQueue { queueName = fanOut.queue }.queueUrl
        ?: throw IllegalStateException("CreateQueue returned no queueUrl for ${fanOut.queue}")
    val queueArn = sqsClient.getQueueAttributes {
        this.queueUrl = queueUrl
        attributeNames = listOf(QueueAttributeName.QueueArn)
    }.attributes?.get(QueueAttributeName.QueueArn)
        ?: throw IllegalStateException("GetQueueAttributes returned no QueueArn for $queueUrl")
    sqsClient.setQueueAttributes {
        this.queueUrl = queueUrl
        attributes = mapOf(QueueAttributeName.Policy to fanOutSendPolicy(topicArn, queueArn))
    }
    val subscriptionArn = sns.topic(topicArn).subscribe("sqs", queueArn) {
        rawMessageDelivery = fanOut.rawMessageDelivery
    }.subscriptionArn
    return SnsSqsFanOutResult(topicArn, queueUrl, queueArn, subscriptionArn)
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
