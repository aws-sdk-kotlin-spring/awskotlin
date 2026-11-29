package io.github.awskotlin.sns.autoconfigure

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.CreateQueueRequest
import aws.sdk.kotlin.services.sqs.model.CreateQueueResponse
import aws.sdk.kotlin.services.sqs.model.GetQueueAttributesRequest
import aws.sdk.kotlin.services.sqs.model.GetQueueAttributesResponse
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.model.SetQueueAttributesRequest
import aws.sdk.kotlin.services.sqs.model.SetQueueAttributesResponse
import io.github.awskotlin.sns.CreateTopicSpec
import io.github.awskotlin.sns.SnsSqsFanOut
import io.github.awskotlin.sns.SnsTemplate
import io.github.awskotlin.sns.SubscribeSpec
import io.github.awskotlin.sns.TopicOperations
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class SnsSqsFanOutAutoConfigurationTest {
    private val runner =
        ApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(SnsSqsFanOutAutoConfiguration::class.java),
        )

    private fun withClientMocks() = runner
        .withBean(SnsTemplate::class.java, { mockk<SnsTemplate>() })
        .withBean(SqsClient::class.java, { mockk<SqsClient>() })

    @Test
    fun `initializer bean is created without descriptors when SqsClient is present`() {
        withClientMocks().run { context ->
            context.getBeanNamesForType(SnsSqsFanOutInitializer::class.java).size shouldBe 1
        }
    }

    @Test
    fun `no initializer bean without a SqsClient bean`() {
        runner.withBean(SnsTemplate::class.java, { mockk<SnsTemplate>() }).run { context ->
            context.getBeanNamesForType(SnsSqsFanOutInitializer::class.java).isEmpty() shouldBe true
        }
    }

    @Test
    fun `awskotlin sns fanout enabled=false removes the initializer bean`() {
        withClientMocks()
            .withPropertyValues("awskotlin.sns.fanout.enabled=false")
            .run { context ->
                context.getBeanNamesForType(SnsSqsFanOutInitializer::class.java).isEmpty() shouldBe true
            }
    }

    @Test
    fun `descriptor beans are collected and initialized`() {
        val sns = mockk<SnsTemplate>(relaxed = true)
        val sqsClient = mockk<SqsClient>(relaxed = true)
        val topicOperations = mockk<TopicOperations>()
        val createTopicSpec = mockk<CreateTopicSpec>()
        val subscribeSpec = mockk<SubscribeSpec>()
        val expectedTopicArn = "arn:aws:sns:us-east-1:000000000000:t"
        val expectedQueueArn = "arn:aws:sqs:us-east-1:000000000000:q"
        coEvery { sns.createTopic("t") } returns createTopicSpec
        coEvery { createTopicSpec.send() } returns expectedTopicArn
        coEvery { sqsClient.createQueue(any<CreateQueueRequest>()) } returns
            CreateQueueResponse { queueUrl = "https://sqs.us-east-1.amazonaws.com/000000000000/q" }
        coEvery { sqsClient.getQueueAttributes(any<GetQueueAttributesRequest>()) } returns
            GetQueueAttributesResponse { attributes = mapOf(QueueAttributeName.QueueArn to expectedQueueArn) }
        coEvery { sqsClient.setQueueAttributes(any<SetQueueAttributesRequest>()) } returns
            SetQueueAttributesResponse { }
        every { sns.topic(expectedTopicArn) } returns topicOperations
        coEvery { topicOperations.subscribe("sqs", expectedQueueArn) } returns subscribeSpec
        every { subscribeSpec.rawMessageDelivery(any()) } returns subscribeSpec
        coEvery { subscribeSpec.send() } returns "$expectedTopicArn:sub-1"

        runner
            .withBean(SnsTemplate::class.java, { sns })
            .withBean(SqsClient::class.java, { sqsClient })
            .withBean(SnsSqsFanOut::class.java, { SnsSqsFanOut("t", "q") })
            .run { context ->
                context.getBeanNamesForType(SnsSqsFanOutInitializer::class.java).size shouldBe 1
                coVerify { sns.createTopic("t") }
                coVerify { createTopicSpec.send() }
                coVerify { topicOperations.subscribe("sqs", expectedQueueArn) }
                coVerify { subscribeSpec.send() }
            }
    }
}
