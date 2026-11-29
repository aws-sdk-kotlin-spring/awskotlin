package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.CreateQueueRequest
import aws.sdk.kotlin.services.sqs.model.CreateQueueResponse
import aws.sdk.kotlin.services.sqs.model.GetQueueAttributesRequest
import aws.sdk.kotlin.services.sqs.model.GetQueueAttributesResponse
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.model.SetQueueAttributesRequest
import aws.sdk.kotlin.services.sqs.model.SetQueueAttributesResponse
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SnsSqsFanOutTest {
    private val sns = mockk<SnsTemplate>()
    private val sqsClient = mockk<SqsClient>()
    private val topicOperations = mockk<TopicOperations>()
    private val createTopicSpec = mockk<CreateTopicSpec>()
    private val subscribeSpec = mockk<SubscribeSpec>()

    private val topicArn = "arn:aws:sns:us-east-1:000000000000:notifications"
    private val queueUrl = "https://sqs.us-east-1.amazonaws.com/000000000000/notifications"
    private val queueArn = "arn:aws:sqs:us-east-1:000000000000:notifications"
    private val subscriptionArn = "arn:aws:sns:us-east-1:000000000000:notifications:sub-1"

    private val createQueueRequest = slot<CreateQueueRequest>()
    private val getQueueAttributesRequest = slot<GetQueueAttributesRequest>()
    private val setQueueAttributesRequest = slot<SetQueueAttributesRequest>()
    private val rawDeliveryArg = slot<Boolean>()

    private fun stubHappyPath() {
        coEvery { sns.createTopic("notifications") } returns createTopicSpec
        coEvery { createTopicSpec.send() } returns topicArn
        coEvery { sqsClient.createQueue(capture(createQueueRequest)) } returns
            CreateQueueResponse { queueUrl = this@SnsSqsFanOutTest.queueUrl }
        coEvery { sqsClient.getQueueAttributes(capture(getQueueAttributesRequest)) } returns
            GetQueueAttributesResponse {
                attributes = mapOf(QueueAttributeName.QueueArn to this@SnsSqsFanOutTest.queueArn)
            }
        coEvery { sqsClient.setQueueAttributes(capture(setQueueAttributesRequest)) } returns
            SetQueueAttributesResponse { }
        every { sns.topic(topicArn) } returns topicOperations
        coEvery { topicOperations.subscribe("sqs", queueArn) } returns subscribeSpec
        every { subscribeSpec.rawMessageDelivery(capture(rawDeliveryArg)) } returns subscribeSpec
        coEvery { subscribeSpec.send() } returns subscriptionArn
    }

    private fun capturedRawMessageDelivery(): Boolean = rawDeliveryArg.captured

    @Test
    fun `initialize creates topic queue policy and subscription`() = runTest {
        stubHappyPath()

        val result = initializeSnsSqsFanOut(sns, sqsClient, SnsSqsFanOut("notifications", "notifications"))

        result.topicArn shouldBe topicArn
        result.queueUrl shouldBe queueUrl
        result.queueArn shouldBe queueArn
        result.subscriptionArn shouldBe subscriptionArn

        coVerify { sns.createTopic("notifications") }
        createQueueRequest.captured.queueName shouldBe "notifications"
        getQueueAttributesRequest.captured.queueUrl shouldBe queueUrl
        getQueueAttributesRequest.captured.attributeNames shouldBe listOf(QueueAttributeName.QueueArn)
        setQueueAttributesRequest.captured.queueUrl shouldBe queueUrl
        val policy = setQueueAttributesRequest.captured.attributes?.get(QueueAttributeName.Policy).shouldNotBeNull()
        policy shouldContain topicArn
        policy shouldContain queueArn
        policy shouldContain "sns.amazonaws.com"
        policy shouldContain "sqs:SendMessage"
        policy shouldContain "aws:SourceArn"
        verify { sns.topic(topicArn) }
        coVerify { topicOperations.subscribe("sqs", queueArn) }
        coVerify { subscribeSpec.send() }
        capturedRawMessageDelivery() shouldBe false
    }

    @Test
    fun `rawMessageDelivery true is forwarded to the subscribe spec`() = runTest {
        stubHappyPath()

        initializeSnsSqsFanOut(
            sns,
            sqsClient,
            SnsSqsFanOut("notifications", "notifications", rawMessageDelivery = true),
        )

        capturedRawMessageDelivery() shouldBe true
    }

    @Test
    fun `createTopic failure propagates`() = runTest {
        coEvery { sns.createTopic("notifications") } returns createTopicSpec
        coEvery { createTopicSpec.send() } throws
            IllegalStateException("CreateTopic returned no topicArn for notifications")

        shouldThrow<IllegalStateException> {
            initializeSnsSqsFanOut(sns, sqsClient, SnsSqsFanOut("notifications", "notifications"))
        }
    }

    @Test
    fun `null queueUrl throws IllegalStateException`() = runTest {
        coEvery { sns.createTopic("notifications") } returns createTopicSpec
        coEvery { createTopicSpec.send() } returns topicArn
        coEvery { sqsClient.createQueue(capture(createQueueRequest)) } returns CreateQueueResponse { }

        shouldThrow<IllegalStateException> {
            initializeSnsSqsFanOut(sns, sqsClient, SnsSqsFanOut("notifications", "notifications"))
        }
    }

    @Test
    fun `null QueueArn throws IllegalStateException`() = runTest {
        coEvery { sns.createTopic("notifications") } returns createTopicSpec
        coEvery { createTopicSpec.send() } returns topicArn
        coEvery { sqsClient.createQueue(capture(createQueueRequest)) } returns
            CreateQueueResponse { queueUrl = this@SnsSqsFanOutTest.queueUrl }
        coEvery { sqsClient.getQueueAttributes(capture(getQueueAttributesRequest)) } returns
            GetQueueAttributesResponse { }

        shouldThrow<IllegalStateException> {
            initializeSnsSqsFanOut(sns, sqsClient, SnsSqsFanOut("notifications", "notifications"))
        }
    }

    @Test
    fun `fanOutSendPolicy grants the topic send permission scoped to the queue`() {
        val policy = fanOutSendPolicy(topicArn, queueArn)

        policy shouldContain "\"Effect\": \"Allow\""
        policy shouldContain "\"Service\": \"sns.amazonaws.com\""
        policy shouldContain "\"Action\": \"sqs:SendMessage\""
        policy shouldContain "\"Resource\": \"$queueArn\""
        policy shouldContain "\"aws:SourceArn\": \"$topicArn\""
    }
}
