package io.github.awskotlin.sns.autoconfigure

import aws.sdk.kotlin.services.sns.model.CreateTopicResponse
import aws.sdk.kotlin.services.sns.model.SubscribeResponse
import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.CreateQueueRequest
import aws.sdk.kotlin.services.sqs.model.CreateQueueResponse
import aws.sdk.kotlin.services.sqs.model.GetQueueAttributesRequest
import aws.sdk.kotlin.services.sqs.model.GetQueueAttributesResponse
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.model.SetQueueAttributesRequest
import aws.sdk.kotlin.services.sqs.model.SetQueueAttributesResponse
import io.github.awskotlin.sns.SnsSqsFanOut
import io.github.awskotlin.sns.SnsTemplate
import io.github.awskotlin.sns.TopicOperations
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class SnsSqsFanOutInitializerTest {
    private val sns = mockk<SnsTemplate>()
    private val sqsClient = mockk<SqsClient>()
    private val topicOperations = mockk<TopicOperations>()

    private val topicArn = "arn:aws:sns:us-east-1:000000000000:notifications"
    private val queueUrl = "https://sqs.us-east-1.amazonaws.com/000000000000/notifications"
    private val queueArn = "arn:aws:sqs:us-east-1:000000000000:notifications"

    @Test
    fun `afterPropertiesSet initializes every declared fan-out`() {
        coEvery { sns.createTopic("notifications", any()) } returns
            CreateTopicResponse { topicArn = this@SnsSqsFanOutInitializerTest.topicArn }
        coEvery { sqsClient.createQueue(any<CreateQueueRequest>()) } returns
            CreateQueueResponse { queueUrl = this@SnsSqsFanOutInitializerTest.queueUrl }
        coEvery { sqsClient.getQueueAttributes(any<GetQueueAttributesRequest>()) } returns
            GetQueueAttributesResponse {
                attributes = mapOf(QueueAttributeName.QueueArn to this@SnsSqsFanOutInitializerTest.queueArn)
            }
        coEvery { sqsClient.setQueueAttributes(any<SetQueueAttributesRequest>()) } returns
            SetQueueAttributesResponse { }
        every { sns.topic(topicArn) } returns topicOperations
        coEvery { topicOperations.subscribe("sqs", queueArn, any()) } returns
            SubscribeResponse { subscriptionArn = "arn:aws:sns:us-east-1:000000000000:notifications:sub-1" }

        val initializer =
            SnsSqsFanOutInitializer(sns, sqsClient, listOf(SnsSqsFanOut("notifications", "notifications")))
        initializer.afterPropertiesSet()

        coVerify { sns.createTopic("notifications", any()) }
        coVerify { sqsClient.createQueue(any<CreateQueueRequest>()) }
        coVerify { sqsClient.getQueueAttributes(any<GetQueueAttributesRequest>()) }
        coVerify { sqsClient.setQueueAttributes(any<SetQueueAttributesRequest>()) }
        coVerify { topicOperations.subscribe("sqs", queueArn, any()) }
    }

    @Test
    fun `afterPropertiesSet with no fan-outs makes no calls`() {
        val initializer = SnsSqsFanOutInitializer(sns, sqsClient, emptyList())

        initializer.afterPropertiesSet()

        verify { sns wasNot Called }
        verify { sqsClient wasNot Called }
    }
}
