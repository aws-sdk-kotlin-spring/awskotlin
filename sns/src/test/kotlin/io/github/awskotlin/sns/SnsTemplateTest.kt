package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.SnsClient
import aws.sdk.kotlin.services.sns.model.CreateTopicRequest
import aws.sdk.kotlin.services.sns.model.CreateTopicResponse
import aws.sdk.kotlin.services.sns.model.DeleteTopicRequest
import aws.sdk.kotlin.services.sns.model.DeleteTopicResponse
import aws.sdk.kotlin.services.sns.model.GetTopicAttributesRequest
import aws.sdk.kotlin.services.sns.model.GetTopicAttributesResponse
import aws.sdk.kotlin.services.sns.model.ListTopicsRequest
import aws.sdk.kotlin.services.sns.model.ListTopicsResponse
import aws.sdk.kotlin.services.sns.model.NotFoundException
import aws.sdk.kotlin.services.sns.model.PublishRequest
import aws.sdk.kotlin.services.sns.model.PublishResponse
import aws.sdk.kotlin.services.sns.model.SubscribeRequest
import aws.sdk.kotlin.services.sns.model.SubscribeResponse
import aws.sdk.kotlin.services.sns.model.Topic
import aws.sdk.kotlin.services.sns.model.UnsubscribeRequest
import aws.sdk.kotlin.services.sns.model.UnsubscribeResponse
import io.github.awskotlin.model.Header
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import org.junit.jupiter.api.Test
import aws.sdk.kotlin.services.sns.model.SnsException as SdkSnsException

class SnsTemplateTest {
    private val client = mockk<SnsClient>()
    private val template = SnsTemplate(client)
    private val topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic"

    @Test
    fun `publish builds PublishRequest with topicArn message and subject and maps the response`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { messageId = "msg-1" }

        val result = template.topic(topicArn).publish("hello", "greeting")

        result shouldBe PublishResult(messageId = "msg-1", sequenceNumber = null)
        request.captured.topicArn shouldBe topicArn
        request.captured.message shouldBe "hello"
        request.captured.subject shouldBe "greeting"
    }

    @Test
    fun `publish without options leaves subject messageStructure and messageAttributes unset`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { }

        template.topic(topicArn).publish("hello")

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
                "eventType" to Header(dataType = "String", stringValue = "order.created")
            )

        template.topic(topicArn).publish("hello") {
            messageStructure("json")
            messageAttributes(attributes)
        }

        request.captured.messageStructure shouldBe "json"
        request.captured.messageAttributes shouldBe attributes.toSnsAttributes()
    }

    @Test
    fun `publish with FIFO ids sets them on the request`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns
            PublishResponse {
                messageId = "msg-fifo"
                sequenceNumber = "1"
            }

        val result =
            template.topic(topicArn).publish("hello") {
                messageGroupId("orders")
                messageDeduplicationId("dedupe-1")
            }

        result shouldBe PublishResult(messageId = "msg-fifo", sequenceNumber = "1")
        request.captured.messageGroupId shouldBe "orders"
        request.captured.messageDeduplicationId shouldBe "dedupe-1"
    }

    @Test
    fun `publish resolves a topic name via ListTopics`() = runTest {
        coEvery { client.listTopics(any<ListTopicsRequest>()) } returns
            ListTopicsResponse {
                topics = listOf(Topic { topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic" })
            }
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { messageId = "msg-1" }

        template.topic("my-topic").publish("hello")

        request.captured.topicArn shouldBe topicArn
    }

    @Test
    fun `publish with unresolvable topic name throws SnsClientException NOT_FOUND without a publish call`() = runTest {
        coEvery { client.listTopics(any<ListTopicsRequest>()) } returns ListTopicsResponse { topics = emptyList() }

        val thrown = shouldThrow<SnsClientException> { template.topic("missing").publish("hello") }

        thrown.code shouldBe SnsClientException.Code.NOT_FOUND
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

        template.topic("my-topic").publish("hello")

        request.captured.topicArn shouldBe topicArn
        requests[1].nextToken shouldBe "token-1"
    }

    @Test
    fun `subscribe builds SubscribeRequest and returns the subscription ARN`() = runTest {
        val request = slot<SubscribeRequest>()
        val subArn = "arn:aws:sns:us-east-1:123456789012:my-topic:sub-1"
        coEvery { client.subscribe(capture(request)) } returns SubscribeResponse { subscriptionArn = subArn }

        val result = template.topic(topicArn).subscribe("email", "user@example.com")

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

        template.topic(topicArn).subscribe("sqs", "arn:aws:sqs:us-east-1:123456789012:my-queue") {
            attributes(filterAttributes)
            returnSubscriptionArn(true)
        }

        request.captured.attributes shouldBe filterAttributes
        request.captured.returnSubscriptionArn shouldBe true
    }

    @Test
    fun `subscribe without options leaves attributes and returnSubscriptionArn unset`() = runTest {
        val request = slot<SubscribeRequest>()
        coEvery { client.subscribe(capture(request)) } returns SubscribeResponse { subscriptionArn = "sub" }

        template.topic(topicArn).subscribe("email", "user@example.com")

        request.captured.attributes.shouldBeNull()
        request.captured.returnSubscriptionArn.shouldBeNull()
    }

    @Test
    fun `subscribe without a subscriptionArn in the response throws IllegalStateException`() = runTest {
        coEvery { client.subscribe(any<SubscribeRequest>()) } returns SubscribeResponse { }

        shouldThrow<SnsClientException> {
            template.topic(topicArn).subscribe("email", "user@example.com")
        }
    }

    @Test
    fun `delete builds DeleteTopicRequest with the resolved topicArn`() = runTest {
        val request = slot<DeleteTopicRequest>()
        coEvery { client.deleteTopic(capture(request)) } returns DeleteTopicResponse { }

        template.deleteTopic(topicArn)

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

        val thrown = shouldThrow<NotFoundException> { template.topic(topicArn).publish("hello") }
        thrown shouldBe failure
    }

    @Test
    fun `subscribe propagates other SDK exceptions unchanged`() = runTest {
        val failure = SdkSnsException("access denied")
        coEvery { client.subscribe(any<SubscribeRequest>()) } throws failure

        val thrown =
            shouldThrow<SdkSnsException> {
                template.topic(topicArn).subscribe("email", "user@example.com")
            }
        thrown shouldBe failure
    }

    @Test
    fun `exists returns true when getTopicAttributes succeeds`() = runTest {
        coEvery { client.getTopicAttributes(any<GetTopicAttributesRequest>()) } returns
            GetTopicAttributesResponse { }

        template.topicExists(topicArn) shouldBe true
    }

    @Test
    fun `exists returns false when topic name cannot be resolved`() = runTest {
        coEvery { client.listTopics(any<ListTopicsRequest>()) } returns ListTopicsResponse { topics = emptyList() }

        template.topicExists("missing") shouldBe false
        coVerify(exactly = 0) { client.getTopicAttributes(any<GetTopicAttributesRequest>()) }
    }

    @Test
    fun `exists returns false when getTopicAttributes throws NotFoundException`() = runTest {
        coEvery { client.getTopicAttributes(any<GetTopicAttributesRequest>()) } throws
            NotFoundException { message = "gone" }

        template.topicExists(topicArn) shouldBe false
    }

    @Test
    fun `exists wraps other SDK exceptions as SnsClientException OPERATION`() = runTest {
        val failure = SdkSnsException("access denied")
        coEvery { client.getTopicAttributes(any<GetTopicAttributesRequest>()) } throws failure

        val thrown = shouldThrow<SnsClientException> { template.topicExists(topicArn) }
        thrown.code shouldBe SnsClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }

    @Test
    fun `exists NotFound for a resolved name invalidates the resolver cache`() = runTest {
        coEvery { client.listTopics(any<ListTopicsRequest>()) } returns
            ListTopicsResponse {
                topics = listOf(Topic { topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic" })
            }
        var attributeCalls = 0
        coEvery { client.getTopicAttributes(any<GetTopicAttributesRequest>()) } coAnswers {
            if (attributeCalls++ == 0) {
                throw NotFoundException { message = "gone" }
            }
            GetTopicAttributesResponse { }
        }

        template.topicExists("my-topic") shouldBe false
        template.topicExists("my-topic") shouldBe true

        coVerify(exactly = 2) { client.listTopics(any<ListTopicsRequest>()) }
        coVerify(exactly = 2) { client.getTopicAttributes(any<GetTopicAttributesRequest>()) }
    }

    @Test
    fun `create builds CreateTopicRequest and returns the topic ARN`() = runTest {
        val request = slot<CreateTopicRequest>()
        val arn = topicArn
        coEvery { client.createTopic(capture(request)) } returns CreateTopicResponse { topicArn = arn }

        template.createTopic("my-topic") shouldBe arn

        request.captured.name shouldBe "my-topic"
        request.captured.attributes.shouldBeNull()
    }

    @Test
    fun `createTopic builds CreateTopicRequest`() = runTest {
        val request = slot<CreateTopicRequest>()
        val arn = topicArn
        coEvery { client.createTopic(capture(request)) } returns CreateTopicResponse { topicArn = arn }

        template.createTopic("my-topic") shouldBe arn
        request.captured.name shouldBe "my-topic"
    }

    @Test
    fun `create passes attributes`() = runTest {
        val request = slot<CreateTopicRequest>()
        val arn = topicArn
        coEvery { client.createTopic(capture(request)) } returns CreateTopicResponse { topicArn = arn }
        val fifoAttributes = mapOf("FifoTopic" to "true")

        template.createTopic("my-topic.fifo") { attributes(fifoAttributes) }

        request.captured.attributes shouldBe fifoAttributes
    }

    @Test
    fun `create without a topicArn in the response throws SnsClientException RESPONSE`() = runTest {
        coEvery { client.createTopic(any<CreateTopicRequest>()) } returns CreateTopicResponse { }

        val thrown = shouldThrow<SnsClientException> { template.createTopic("my-topic") }
        thrown.code shouldBe SnsClientException.Code.RESPONSE
    }

    @Test
    fun `create wraps SDK exceptions as SnsClientException OPERATION`() = runTest {
        val failure = SdkSnsException("access denied")
        coEvery { client.createTopic(any<CreateTopicRequest>()) } throws failure

        val thrown = shouldThrow<SnsClientException> { template.createTopic("my-topic") }
        thrown.code shouldBe SnsClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }

    @Test
    fun `publish serializes a non-string payload`() = runTest {
        val request = slot<PublishRequest>()
        coEvery { client.publish(capture(request)) } returns PublishResponse { messageId = "msg-1" }

        template.topic(topicArn).publish(PublishedOrder(7))

        request.captured.message shouldBe """{"orderId":7}"""
    }
}

@Serializable
data class PublishedOrder(val orderId: Int)
