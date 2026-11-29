package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.CreateTopicRequest
import aws.sdk.kotlin.services.sns.model.CreateTopicResponse
import aws.sdk.kotlin.services.sns.model.DeleteTopicRequest
import aws.sdk.kotlin.services.sns.model.DeleteTopicResponse
import aws.sdk.kotlin.services.sns.model.ListTopicsRequest
import aws.sdk.kotlin.services.sns.model.ListTopicsResponse
import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import aws.sdk.kotlin.services.sns.model.NotFoundException
import aws.sdk.kotlin.services.sns.model.PublishRequest
import aws.sdk.kotlin.services.sns.model.PublishResponse
import aws.sdk.kotlin.services.sns.model.SnsException
import aws.sdk.kotlin.services.sns.model.SubscribeRequest
import aws.sdk.kotlin.services.sns.model.SubscribeResponse
import aws.sdk.kotlin.services.sns.model.Topic
import aws.sdk.kotlin.services.sns.model.UnsubscribeRequest
import aws.sdk.kotlin.services.sns.model.UnsubscribeResponse
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SnsTemplateTest {
    private val client = mockk<SnsClient>()
    private val template = SnsTemplate(client)
    private val topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic"

    @Test
    fun `publish builds PublishRequest with topicArn message and subject and maps the response`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { messageId = "msg-1" }

        val result = template.topic(topicArn).publish("hello").subject("greeting").send()

        result shouldBe PublishResult(messageId = "msg-1", sequenceNumber = null)
        request.captured.topicArn shouldBe topicArn
        request.captured.message shouldBe "hello"
        request.captured.subject shouldBe "greeting"
    }

    @Test
    fun `publish without options leaves subject messageStructure and messageAttributes unset`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { }

        template.topic(topicArn).publish("hello").send()

        request.captured.topicArn shouldBe topicArn
        request.captured.message shouldBe "hello"
        request.captured.subject.shouldBeNull()
        request.captured.messageStructure.shouldBeNull()
        request.captured.messageAttributes.shouldBeNull()
    }

    @Test
    fun `publish with messageStructure and messageAttributes sets them on the request`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { }
        val attributes =
            mapOf(
                "eventType" to
                    MessageAttributeValue {
                        dataType = "String"
                        stringValue = "order.created"
                    }
            )

        template.topic(topicArn).publish("hello")
            .messageStructure("json")
            .messageAttributes(attributes)
            .send()

        request.captured.messageStructure shouldBe "json"
        request.captured.messageAttributes shouldBe attributes
    }

    @Test
    fun `publish resolves a topic name via ListTopics`() = runTest {
        coEvery { client.listTopics(any<ListTopicsRequest>()) } returns
            ListTopicsResponse {
                topics = listOf(Topic { topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic" })
            }
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { messageId = "msg-1" }

        template.topic("my-topic").publish("hello").send()

        request.captured.topicArn shouldBe topicArn
    }

    @Test
    fun `publish with unresolvable topic name throws SnsTopicNotFoundException without a publish call`() = runTest {
        coEvery { client.listTopics(any<ListTopicsRequest>()) } returns ListTopicsResponse { topics = emptyList() }

        val thrown = shouldThrow<SnsTopicNotFoundException> { template.topic("missing").publish("hello").send() }

        thrown.message shouldBe "Topic not found: missing"
        coVerify(exactly = 0) { client.publish(any<PublishRequest>()) }
    }

    @Test
    fun `resolver follows listTopics pages until the name matches`() = runTest {
        val requests = mutableListOf<ListTopicsRequest>()
        coEvery { client.listTopics(any<ListTopicsRequest>()) } coAnswers {
            val request = firstArg<ListTopicsRequest>()
            requests += request
            when (requests.size) {
                1 ->
                    ListTopicsResponse {
                        topics = listOf(Topic { topicArn = "arn:aws:sns:us-east-1:123456789012:other" })
                        nextToken = "token-1"
                    }

                else ->
                    ListTopicsResponse {
                        topics = listOf(Topic { topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic" })
                    }
            }
        }
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { }

        template.topic("my-topic").publish("hello").send()

        request.captured.topicArn shouldBe topicArn
        requests[1].nextToken shouldBe "token-1"
    }

    @Test
    fun `subscribe builds SubscribeRequest and returns the subscription ARN`() = runTest {
        val request = slot<SubscribeRequest>()
        val subArn = "arn:aws:sns:us-east-1:123456789012:my-topic:sub-1"
        coEvery { client.subscribe(capture(request)) } returns SubscribeResponse { subscriptionArn = subArn }

        val result = template.topic(topicArn).subscribe("email", "user@example.com").send()

        result shouldBe subArn
        request.captured.topicArn shouldBe topicArn
        request.captured.protocol shouldBe "email"
        request.captured.endpoint shouldBe "user@example.com"
    }

    @Test
    fun `subscribe with attributes and returnSubscriptionArn sets them on the request`() = runTest {
        val request = slot<SubscribeRequest>()
        coEvery { client.subscribe(capture(request)) } returns SubscribeResponse { subscriptionArn = "sub" }
        val filterAttributes = mapOf("FilterPolicy" to """{"eventType":["order.created"]}""")

        template.topic(topicArn).subscribe("sqs", "arn:aws:sqs:us-east-1:123456789012:my-queue")
            .attributes(filterAttributes)
            .returnSubscriptionArn(true)
            .send()

        request.captured.attributes shouldBe filterAttributes
        request.captured.returnSubscriptionArn shouldBe true
    }

    @Test
    fun `subscribe without options leaves attributes and returnSubscriptionArn unset`() = runTest {
        val request = slot<SubscribeRequest>()
        coEvery { client.subscribe(capture(request)) } returns SubscribeResponse { subscriptionArn = "sub" }

        template.topic(topicArn).subscribe("email", "user@example.com").send()

        request.captured.attributes.shouldBeNull()
        request.captured.returnSubscriptionArn.shouldBeNull()
    }

    @Test
    fun `subscribe without a subscriptionArn in the response throws IllegalStateException`() = runTest {
        coEvery { client.subscribe(any<SubscribeRequest>()) } returns SubscribeResponse { }

        shouldThrow<IllegalStateException> {
            template.topic(topicArn).subscribe("email", "user@example.com").send()
        }
    }

    @Test
    fun `delete builds DeleteTopicRequest with the resolved topicArn`() = runTest {
        val request = slot<DeleteTopicRequest>()
        coEvery { client.deleteTopic(capture(request)) } returns DeleteTopicResponse { }

        template.topic(topicArn).delete()

        request.captured.topicArn shouldBe topicArn
    }

    @Test
    fun `unsubscribe builds UnsubscribeRequest with subscriptionArn`() = runTest {
        val request = slot<UnsubscribeRequest>()
        coEvery { client.unsubscribe(capture(request)) } returns UnsubscribeResponse { }
        val subscriptionArn = "arn:aws:sns:us-east-1:123456789012:my-topic:sub-1"

        template.unsubscribe(subscriptionArn)

        request.captured.subscriptionArn shouldBe subscriptionArn
    }

    @Test
    fun `publish propagates NotFoundException unchanged`() = runTest {
        val failure = NotFoundException { message = "topic not found" }
        coEvery { client.publish(any<PublishRequest>()) } throws failure

        val thrown = shouldThrow<NotFoundException> { template.topic(topicArn).publish("hello").send() }
        thrown shouldBe failure
    }

    @Test
    fun `subscribe propagates other SDK exceptions unchanged`() = runTest {
        val failure = SnsException("access denied")
        coEvery { client.subscribe(any<SubscribeRequest>()) } throws failure

        val thrown =
            shouldThrow<SnsException> {
                template.topic(topicArn).subscribe("email", "user@example.com").send()
            }
        thrown shouldBe failure
    }

    @Test
    fun `createTopic builds CreateTopicRequest and returns the topic ARN`() = runTest {
        val request = slot<CreateTopicRequest>()
        val arn = topicArn
        coEvery { client.createTopic(capture(request)) } returns CreateTopicResponse { topicArn = arn }

        template.createTopic("my-topic").send() shouldBe arn

        request.captured.name shouldBe "my-topic"
        request.captured.attributes.shouldBeNull()
    }

    @Test
    fun `createTopic passes attributes`() = runTest {
        val request = slot<CreateTopicRequest>()
        val arn = topicArn
        coEvery { client.createTopic(capture(request)) } returns CreateTopicResponse { topicArn = arn }
        val fifoAttributes = mapOf("FifoTopic" to "true")

        template.createTopic("my-topic.fifo").attributes(fifoAttributes).send()

        request.captured.attributes shouldBe fifoAttributes
    }

    @Test
    fun `createTopic without a topicArn in the response throws IllegalStateException`() = runTest {
        coEvery { client.createTopic(any<CreateTopicRequest>()) } returns CreateTopicResponse { }

        shouldThrow<IllegalStateException> { template.createTopic("my-topic").send() }
    }

    @Test
    fun `createTopic propagates SDK exceptions unchanged`() = runTest {
        val failure = SnsException("access denied")
        coEvery { client.createTopic(any<CreateTopicRequest>()) } throws failure

        val thrown = shouldThrow<SnsException> { template.createTopic("my-topic").send() }
        thrown shouldBe failure
    }
}
