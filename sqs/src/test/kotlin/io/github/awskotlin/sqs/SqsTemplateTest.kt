package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.BatchResultErrorEntry
import aws.sdk.kotlin.services.sqs.model.ChangeMessageVisibilityRequest
import aws.sdk.kotlin.services.sqs.model.ChangeMessageVisibilityResponse
import aws.sdk.kotlin.services.sqs.model.CreateQueueRequest
import aws.sdk.kotlin.services.sqs.model.CreateQueueResponse
import aws.sdk.kotlin.services.sqs.model.DeleteMessageBatchRequest
import aws.sdk.kotlin.services.sqs.model.DeleteMessageBatchResponse
import aws.sdk.kotlin.services.sqs.model.DeleteMessageRequest
import aws.sdk.kotlin.services.sqs.model.DeleteMessageResponse
import aws.sdk.kotlin.services.sqs.model.DeleteQueueRequest
import aws.sdk.kotlin.services.sqs.model.DeleteQueueResponse
import aws.sdk.kotlin.services.sqs.model.GetQueueUrlRequest
import aws.sdk.kotlin.services.sqs.model.GetQueueUrlResponse
import aws.sdk.kotlin.services.sqs.model.Message
import aws.sdk.kotlin.services.sqs.model.MessageAttributeValue
import aws.sdk.kotlin.services.sqs.model.MessageNotInflight
import aws.sdk.kotlin.services.sqs.model.MessageSystemAttributeName
import aws.sdk.kotlin.services.sqs.model.QueueAttributeName
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import aws.sdk.kotlin.services.sqs.model.ReceiptHandleIsInvalid
import aws.sdk.kotlin.services.sqs.model.ReceiveMessageRequest
import aws.sdk.kotlin.services.sqs.model.ReceiveMessageResponse
import aws.sdk.kotlin.services.sqs.model.SendMessageBatchRequest
import aws.sdk.kotlin.services.sqs.model.SendMessageBatchResponse
import aws.sdk.kotlin.services.sqs.model.SendMessageBatchResultEntry
import aws.sdk.kotlin.services.sqs.model.SendMessageRequest
import aws.sdk.kotlin.services.sqs.model.SendMessageResponse
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds
import aws.sdk.kotlin.services.sqs.model.SqsException as SdkSqsException

class SqsTemplateTest {
    private val client = mockk<SqsClient>()
    private val template = SqsTemplate(client)
    private val queueName = "orders"
    private val queueUrl = "https://sqs.us-east-1.amazonaws.com/123456789012/orders"
    private val orderJson = """{"id":"o-1","quantity":2}"""

    private fun stubQueueUrl() {
        val url = queueUrl
        coEvery { client.getQueueUrl(any<GetQueueUrlRequest>()) } returns GetQueueUrlResponse { queueUrl = url }
    }

    private fun sdkMessage(body: String) = Message {
        messageId = "m-1"
        receiptHandle = "rh-1"
        this.body = body
        attributes = mapOf(MessageSystemAttributeName.SentTimestamp to "1700000000000")
        messageAttributes =
            mapOf(
                "trace" to
                    MessageAttributeValue {
                        dataType = "String"
                        stringValue = "t-1"
                    }
            )
    }

    private fun receivedMessage() = SqsMessage(
        payload = "p",
        messageId = "m-1",
        receiptHandle = "rh-1",
        body = "p",
        attributes = emptyMap(),
        messageAttributes = emptyMap()
    )

    @Test
    fun `message send serializes payload as JSON and resolves queue by name`() = runTest {
        val queueRequest = slot<GetQueueUrlRequest>()
        val url = queueUrl
        coEvery { client.getQueueUrl(capture(queueRequest)) } returns GetQueueUrlResponse { queueUrl = url }
        val request = slot<SendMessageRequest>()
        coEvery { client.sendMessage(capture(request)) } returns SendMessageResponse { messageId = "sent-1" }

        val result = template.queue(queueName).send(Order("o-1", 2))

        result shouldBe SendResult(messageId = "sent-1", sequenceNumber = null)
        queueRequest.captured.queueName shouldBe queueName
        request.captured.queueUrl shouldBe queueUrl
        request.captured.messageBody shouldBe orderJson
        request.captured.delaySeconds.shouldBeNull()
    }

    @Test
    fun `message send passes String payload through unchanged`() = runTest {
        stubQueueUrl()
        val request = slot<SendMessageRequest>()
        coEvery { client.sendMessage(capture(request)) } returns SendMessageResponse { }

        template.queue(queueName).send("plain text")

        request.captured.messageBody shouldBe "plain text"
    }

    @Test
    fun `message send accepts queue URL without resolution`() = runTest {
        val request = slot<SendMessageRequest>()
        coEvery { client.sendMessage(capture(request)) } returns SendMessageResponse { }

        template.queue(queueUrl).send("hello")

        request.captured.queueUrl shouldBe queueUrl
        coVerify(exactly = 0) { client.getQueueUrl(any<GetQueueUrlRequest>()) }
    }

    @Test
    fun `message send sets delaySeconds from delay`() = runTest {
        stubQueueUrl()
        val request = slot<SendMessageRequest>()
        coEvery { client.sendMessage(capture(request)) } returns SendMessageResponse { }

        template.queue(queueName).send("hello", 5.seconds)

        request.captured.delaySeconds shouldBe 5
    }

    @Test
    fun `message send sets message group, deduplication id and attributes`() = runTest {
        stubQueueUrl()
        val request = slot<SendMessageRequest>()
        coEvery { client.sendMessage(capture(request)) } returns SendMessageResponse { }
        val attributes =
            mapOf(
                "trace" to
                    MessageAttributeValue {
                        dataType = "String"
                        stringValue = "t-1"
                    }
            )

        template.queue(queueName).send("hello") {
            messageGroupId("g-1")
            messageDeduplicationId("d-1")
            messageAttributes(attributes)
        }

        request.captured.messageGroupId shouldBe "g-1"
        request.captured.messageDeduplicationId shouldBe "d-1"
        request.captured.messageAttributes shouldBe attributes
    }

    @Test
    fun `message send rejects negative delay without SDK send call`() = runTest {
        shouldThrow<SqsClientException> {
            template.queue(queueName).send("hello", (-1).seconds)
        }
        coVerify(exactly = 0) { client.sendMessage(any<SendMessageRequest>()) }
    }

    @Test
    fun `message send rejects delay above 900 seconds without SDK send call`() = runTest {
        shouldThrow<SqsClientException> {
            template.queue(queueName).send("hello", 901.seconds)
        }
        coVerify(exactly = 0) { client.sendMessage(any<SendMessageRequest>()) }
    }

    @Test
    fun `message send maps QueueDoesNotExist from sendMessage with cause`() = runTest {
        stubQueueUrl()
        val failure = QueueDoesNotExist { message = "queue vanished" }
        coEvery { client.sendMessage(any<SendMessageRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { template.queue(queueName).send("hello") }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `message sendBatch serializes payloads and builds batch entries`() = runTest {
        stubQueueUrl()
        val request = slot<SendMessageBatchRequest>()
        coEvery { client.sendMessageBatch(capture(request)) } returns
            SendMessageBatchResponse {
                successful =
                    listOf(
                        SendMessageBatchResultEntry {
                            id = "1"
                            messageId = "sent-1"
                            md5OfMessageBody = "md5-1"
                        },
                        SendMessageBatchResultEntry {
                            id = "2"
                            messageId = "sent-2"
                            md5OfMessageBody = "md5-2"
                        }
                    )
                failed = emptyList()
            }

        val result = template.queue(queueName).sendBatch(listOf(Order("o-1", 2), "plain text"))

        result shouldBe
            listOf(
                SendResult(messageId = "sent-1", sequenceNumber = null),
                SendResult(messageId = "sent-2", sequenceNumber = null)
            )
        request.captured.queueUrl shouldBe queueUrl
        request.captured.entries?.map { it.id } shouldBe listOf("1", "2")
        request.captured.entries?.map { it.messageBody } shouldBe listOf(orderJson, "plain text")
        request.captured.entries?.forEach { it.delaySeconds.shouldBeNull() }
    }

    @Test
    fun `message sendBatch sets delay, group, deduplication id and attributes on every entry`() = runTest {
        stubQueueUrl()
        val request = slot<SendMessageBatchRequest>()
        coEvery { client.sendMessageBatch(capture(request)) } returns
            SendMessageBatchResponse {
                successful =
                    listOf(
                        SendMessageBatchResultEntry {
                            id = "1"
                            messageId = "sent-1"
                            sequenceNumber = "10"
                            md5OfMessageBody = "md5-1"
                        }
                    )
                failed = emptyList()
            }
        val attributes =
            mapOf(
                "trace" to
                    MessageAttributeValue {
                        dataType = "String"
                        stringValue = "t-1"
                    }
            )

        val result =
            template.queue(queueName).sendBatch(listOf("hello"), 5.seconds) {
                messageGroupId("g-1")
                messageDeduplicationId("d-1")
                messageAttributes(attributes)
            }

        result shouldBe listOf(SendResult(messageId = "sent-1", sequenceNumber = "10"))
        val entry = request.captured.entries!!.single()
        entry.delaySeconds shouldBe 5
        entry.messageGroupId shouldBe "g-1"
        entry.messageDeduplicationId shouldBe "d-1"
        entry.messageAttributes shouldBe attributes
    }

    @Test
    fun `message sendBatch of no payloads makes no SDK call`() = runTest {
        template.queue(queueName).sendBatch(emptyList()) shouldBe emptyList()

        coVerify(exactly = 0) { client.sendMessageBatch(any<SendMessageBatchRequest>()) }
        coVerify(exactly = 0) { client.getQueueUrl(any<GetQueueUrlRequest>()) }
    }

    @Test
    fun `message sendBatch rejects more than 10 payloads without SDK send call`() = runTest {
        shouldThrow<SqsClientException> {
            template.queue(queueName).sendBatch((1..11).map { "m-$it" })
        }.code shouldBe SqsClientException.Code.VALIDATION
        coVerify(exactly = 0) { client.sendMessageBatch(any<SendMessageBatchRequest>()) }
    }

    @Test
    fun `message sendBatch rejects delay above 900 seconds without SDK send call`() = runTest {
        shouldThrow<SqsClientException> {
            template.queue(queueName).sendBatch(listOf("hello"), 901.seconds)
        }.code shouldBe SqsClientException.Code.VALIDATION
        coVerify(exactly = 0) { client.sendMessageBatch(any<SendMessageBatchRequest>()) }
    }

    @Test
    fun `message sendBatch throws naming the failed entries`() = runTest {
        stubQueueUrl()
        coEvery { client.sendMessageBatch(any<SendMessageBatchRequest>()) } returns
            SendMessageBatchResponse {
                successful =
                    listOf(
                        SendMessageBatchResultEntry {
                            id = "1"
                            messageId = "sent-1"
                            md5OfMessageBody = "md5-1"
                        }
                    )
                failed =
                    listOf(
                        BatchResultErrorEntry {
                            id = "2"
                            code = "InvalidMessageContents"
                            message = "bad body"
                        }
                    )
            }

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).sendBatch(listOf("ok", "bad"))
        }
        thrown.code shouldBe SqsClientException.Code.OPERATION
        thrown.message shouldBe "Failed to send 1 message(s) on $queueName: bad body"
    }

    @Test
    fun `message sendBatch maps QueueDoesNotExist from sendMessageBatch with cause`() = runTest {
        stubQueueUrl()
        val failure = QueueDoesNotExist { message = "queue vanished" }
        coEvery { client.sendMessageBatch(any<SendMessageBatchRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).sendBatch(listOf("hello"))
        }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `url resolves the queue URL`() = runTest {
        stubQueueUrl()

        template.queue(queueName).url() shouldBe queueUrl
    }

    @Test
    fun `exists returns true when the queue resolves`() = runTest {
        stubQueueUrl()

        template.queueExists(queueName) shouldBe true
    }

    @Test
    fun `exists returns false when the queue does not resolve`() = runTest {
        coEvery { client.getQueueUrl(any<GetQueueUrlRequest>()) } throws QueueDoesNotExist { }

        template.queueExists(queueName) shouldBe false
    }

    @Test
    fun `receive returns null for empty response and builds expected request`() = runTest {
        stubQueueUrl()
        val request = slot<ReceiveMessageRequest>()
        coEvery { client.receiveMessage(capture(request)) } returns ReceiveMessageResponse { messages = emptyList() }

        template.queue(queueName).receive(String::class.java).singleOrNull().shouldBeNull()

        request.captured.queueUrl shouldBe queueUrl
        request.captured.maxNumberOfMessages shouldBe 1
        request.captured.waitTimeSeconds shouldBe 10
        request.captured.messageAttributeNames shouldBe listOf("All")
        request.captured.messageSystemAttributeNames shouldBe listOf(MessageSystemAttributeName.All)
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `receive AUTO converts payload and deletes message`() = runTest {
        stubQueueUrl()
        val message = sdkMessage(orderJson)
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(message) }
        val deleteRequest = slot<DeleteMessageRequest>()
        coEvery { client.deleteMessage(capture(deleteRequest)) } returns DeleteMessageResponse { }

        val result = template.queue(queueName).receive(Order::class.java).singleOrNull()

        result shouldBe
            SqsMessage(
                payload = Order("o-1", 2),
                messageId = "m-1",
                receiptHandle = "rh-1",
                body = orderJson,
                attributes = mapOf("SentTimestamp" to "1700000000000"),
                messageAttributes = message.messageAttributes!!
            )
        deleteRequest.captured.queueUrl shouldBe queueUrl
        deleteRequest.captured.receiptHandle shouldBe "rh-1"
    }

    @Test
    fun `receive MANUAL does not delete message`() = runTest {
        stubQueueUrl()
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(sdkMessage(orderJson)) }

        val result = template.queue(queueName).receive(Order::class.java)
            .acknowledgement(AcknowledgementMode.MANUAL)
            .singleOrNull()

        result!!.payload shouldBe Order("o-1", 2)
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `receive FAIL conversion failure throws and does not delete message`() = runTest {
        stubQueueUrl()
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(sdkMessage("{not json")) }

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).receive(Order::class.java).singleOrNull()
        }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `receive SKIP drops conversion failures without deleting them`() = runTest {
        stubQueueUrl()
        val valid = Message {
            messageId = "m-1";
            receiptHandle = "rh-1";
            body = orderJson
        }
        val invalid = Message {
            messageId = "m-2";
            receiptHandle = "rh-2";
            body = "{not json"
        }
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(valid, invalid) }

        val result = template.queue(queueName).receive(Order::class.java)
            .onConversionError(ConversionErrorPolicy.SKIP)
            .acknowledgement(AcknowledgementMode.MANUAL)
            .list()

        result.map { it.messageId } shouldBe listOf("m-1")
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `single throws NoSuchElementException for empty response`() = runTest {
        stubQueueUrl()
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = emptyList() }

        shouldThrow<NoSuchElementException> {
            template.queue(queueName).receive(String::class.java).single()
        }
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `list converts all messages and deletes each in AUTO`() = runTest {
        stubQueueUrl()
        val secondJson = """{"id":"o-2","quantity":3}"""
        val first = Message {
            messageId = "m-1";
            receiptHandle = "rh-1";
            body = orderJson
        }
        val second = Message {
            messageId = "m-2";
            receiptHandle = "rh-2";
            body = secondJson
        }
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(first, second) }
        val deleteRequests = mutableListOf<DeleteMessageRequest>()
        coEvery { client.deleteMessage(capture(deleteRequests)) } returns DeleteMessageResponse { }

        val result = template.queue(queueName).receive(Order::class.java).list()

        result.map { it.payload } shouldBe listOf(Order("o-1", 2), Order("o-2", 3))
        result.map { it.messageId } shouldBe listOf("m-1", "m-2")
        deleteRequests.map { it.receiptHandle } shouldBe listOf("rh-1", "rh-2")
        deleteRequests.forEach { it.queueUrl shouldBe queueUrl }
    }

    @Test
    fun `list conversion failure deletes no message`() = runTest {
        stubQueueUrl()
        val valid = Message {
            messageId = "m-1";
            receiptHandle = "rh-1";
            body = orderJson
        }
        val invalid = Message {
            messageId = "m-2";
            receiptHandle = "rh-2";
            body = "{not json"
        }
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(valid, invalid) }

        shouldThrow<SqsClientException> {
            template.queue(queueName).receive(Order::class.java).list()
        }
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `list sets maxNumberOfMessages from maxMessages`() = runTest {
        stubQueueUrl()
        val request = slot<ReceiveMessageRequest>()
        coEvery { client.receiveMessage(capture(request)) } returns ReceiveMessageResponse { messages = emptyList() }

        template.queue(queueName).receive(String::class.java).maxMessages(5).list()

        request.captured.maxNumberOfMessages shouldBe 5
    }

    @Test
    fun `receive sets visibilityTimeout on request`() = runTest {
        stubQueueUrl()
        val request = slot<ReceiveMessageRequest>()
        coEvery { client.receiveMessage(capture(request)) } returns ReceiveMessageResponse { }

        template.queue(queueName).receive(String::class.java).visibilityTimeout(30.seconds).singleOrNull()

        request.captured.visibilityTimeout shouldBe 30
    }

    @Test
    fun `receive clamps timeout to 20 seconds`() = runTest {
        stubQueueUrl()
        val request = slot<ReceiveMessageRequest>()
        coEvery { client.receiveMessage(capture(request)) } returns ReceiveMessageResponse { }

        template.queue(queueName).receive(String::class.java).timeout(60.seconds).singleOrNull()

        request.captured.waitTimeSeconds shouldBe 20
    }

    @Test
    fun `receive rejects negative timeout without SDK receive call`() = runTest {
        shouldThrow<SqsClientException> {
            template.queue(queueName).receive(String::class.java).timeout((-1).seconds).singleOrNull()
        }
        coVerify(exactly = 0) { client.receiveMessage(any<ReceiveMessageRequest>()) }
    }

    @Test
    fun `receive AUTO delete failure wraps SqsClientException with cause`() = runTest {
        stubQueueUrl()
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(sdkMessage("hello")) }
        val failure = SdkSqsException("delete denied")
        coEvery { client.deleteMessage(any<DeleteMessageRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).receive(String::class.java).singleOrNull()
        }
        thrown.cause shouldBe failure
    }

    @Test
    fun `reified receive infers target type`() = runTest {
        stubQueueUrl()
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } returns
            ReceiveMessageResponse { messages = listOf(sdkMessage(orderJson)) }

        val result = template.queue(queueName).receive<Order>()
            .acknowledgement(AcknowledgementMode.MANUAL)
            .singleOrNull()

        result!!.payload shouldBe Order("o-1", 2)
        coVerify(exactly = 0) { client.deleteMessage(any<DeleteMessageRequest>()) }
    }

    @Test
    fun `receive maps QueueDoesNotExist from receiveMessage with cause`() = runTest {
        stubQueueUrl()
        val failure = QueueDoesNotExist { message = "queue vanished" }
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).receive(String::class.java).singleOrNull()
        }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `flow drains the queue and completes after an empty poll`() = runTest {
        stubQueueUrl()
        var calls = 0
        coEvery { client.receiveMessage(any<ReceiveMessageRequest>()) } coAnswers {
            calls++
            when (calls) {
                1 ->
                    ReceiveMessageResponse {
                        messages = listOf(sdkMessage("hello-a"), sdkMessage("hello-b"))
                    }

                else -> ReceiveMessageResponse { messages = emptyList() }
            }
        }
        coEvery { client.deleteMessage(any<DeleteMessageRequest>()) } returns DeleteMessageResponse { }

        val payloads = template.queue(queueName).receive<String>().maxMessages(2).flow()
            .map { it.payload }
            .toList()

        payloads shouldBe listOf("hello-a", "hello-b")
        calls shouldBe 2
    }

    @Test
    fun `acknowledge deletes with receipt handle and resolved URL`() = runTest {
        stubQueueUrl()
        val request = slot<DeleteMessageRequest>()
        coEvery { client.deleteMessage(capture(request)) } returns DeleteMessageResponse { }

        template.queue(queueName).acknowledge(receivedMessage())

        request.captured.queueUrl shouldBe queueUrl
        request.captured.receiptHandle shouldBe "rh-1"
    }

    @Test
    fun `acknowledge batch deletes all messages in one request`() = runTest {
        stubQueueUrl()
        val request = slot<DeleteMessageBatchRequest>()
        coEvery { client.deleteMessageBatch(capture(request)) } returns
            DeleteMessageBatchResponse {
                successful = emptyList()
                failed = emptyList()
            }

        template.queue(queueName).acknowledge(
            listOf(
                receivedMessage(),
                receivedMessage().copy(messageId = "m-2", receiptHandle = "rh-2")
            )
        )

        request.captured.queueUrl shouldBe queueUrl
        request.captured.entries?.map { it.receiptHandle } shouldBe listOf("rh-1", "rh-2")
    }

    @Test
    fun `acknowledge batch throws naming the failed entries`() = runTest {
        stubQueueUrl()
        coEvery { client.deleteMessageBatch(any<DeleteMessageBatchRequest>()) } returns
            DeleteMessageBatchResponse {
                successful = emptyList()
                failed =
                    listOf(
                        BatchResultErrorEntry {
                            id = "2"
                            code = "ReceiptHandleIsInvalid"
                            message = "bad handle"
                        }
                    )
            }

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).acknowledge(
                listOf(
                    receivedMessage(),
                    receivedMessage().copy(messageId = "m-2", receiptHandle = "rh-2")
                )
            )
        }
        thrown.message shouldBe "Failed to delete 1 message(s) on $queueName: bad handle"
    }

    @Test
    fun `acknowledge batch of no messages makes no SDK call`() = runTest {
        template.queue(queueName).acknowledge(emptyList())

        coVerify(exactly = 0) { client.deleteMessageBatch(any<DeleteMessageBatchRequest>()) }
        coVerify(exactly = 0) { client.getQueueUrl(any<GetQueueUrlRequest>()) }
    }

    @Test
    fun `reject sets visibility timeout to zero`() = runTest {
        stubQueueUrl()
        val request = slot<ChangeMessageVisibilityRequest>()
        coEvery { client.changeMessageVisibility(capture(request)) } returns ChangeMessageVisibilityResponse { }

        template.queue(queueName).reject(receivedMessage())

        request.captured.queueUrl shouldBe queueUrl
        request.captured.receiptHandle shouldBe "rh-1"
        request.captured.visibilityTimeout shouldBe 0
    }

    @Test
    fun `acknowledge maps ReceiptHandleIsInvalid with cause`() = runTest {
        stubQueueUrl()
        val failure = ReceiptHandleIsInvalid { message = "bad handle" }
        coEvery { client.deleteMessage(any<DeleteMessageRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { template.queue(queueName).acknowledge(receivedMessage()) }
        thrown.cause shouldBe failure
    }

    @Test
    fun `reject maps MessageNotInflight with cause`() = runTest {
        stubQueueUrl()
        val failure = MessageNotInflight { }
        coEvery { client.changeMessageVisibility(any<ChangeMessageVisibilityRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { template.queue(queueName).reject(receivedMessage()) }
        thrown.cause shouldBe failure
    }

    @Test
    fun `acknowledge maps QueueDoesNotExist with cause`() = runTest {
        stubQueueUrl()
        val failure = QueueDoesNotExist { message = "queue vanished" }
        coEvery { client.deleteMessage(any<DeleteMessageRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> {
            template.queue(queueName).acknowledge(receivedMessage())
        }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `queue makes no request`() = runTest {
        template.queue(queueName)
        confirmVerified(client)
    }

    @Test
    fun `create builds CreateQueueRequest with queue name and no resolution`() = runTest {
        val request = slot<CreateQueueRequest>()
        val url = queueUrl
        coEvery { client.createQueue(capture(request)) } returns CreateQueueResponse { queueUrl = url }

        val result = template.createQueue(queueName)

        result shouldBe CreateQueueResult(queueUrl = queueUrl)
        request.captured.queueName shouldBe queueName
        request.captured.attributes.shouldBeNull()
        request.captured.tags.shouldBeNull()
        coVerify(exactly = 0) { client.getQueueUrl(any<GetQueueUrlRequest>()) }
    }

    @Test
    fun `create passes attributes and tags`() = runTest {
        val request = slot<CreateQueueRequest>()
        val url = queueUrl
        coEvery { client.createQueue(capture(request)) } returns CreateQueueResponse { queueUrl = url }
        val queueAttributes: Map<QueueAttributeName, String> = mapOf(QueueAttributeName.VisibilityTimeout to "30")
        val queueTags = mapOf("env" to "test")

        template.createQueue(queueName) {
            attributes(queueAttributes)
            tags(queueTags)
        }

        request.captured.attributes shouldBe queueAttributes
        request.captured.tags shouldBe queueTags
    }

    @Test
    fun `create maps SqsClientException with cause`() = runTest {
        val failure = SdkSqsException("create denied")
        coEvery { client.createQueue(any<CreateQueueRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { template.createQueue(queueName) }
        thrown.code shouldBe SqsClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }

    @Test
    fun `deleteQueue builds DeleteQueueRequest with the resolved queue URL`() = runTest {
        stubQueueUrl()
        val request = slot<DeleteQueueRequest>()
        coEvery { client.deleteQueue(capture(request)) } returns DeleteQueueResponse { }

        template.deleteQueue(queueName)

        request.captured.queueUrl shouldBe queueUrl
    }

    @Test
    fun `deleteQueue maps QueueDoesNotExist as NOT_FOUND`() = runTest {
        stubQueueUrl()
        val failure = QueueDoesNotExist { message = "gone" }
        coEvery { client.deleteQueue(any<DeleteQueueRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { template.deleteQueue(queueName) }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `deleteQueue wraps other SDK exceptions as OPERATION`() = runTest {
        stubQueueUrl()
        val failure = SdkSqsException("delete denied")
        coEvery { client.deleteQueue(any<DeleteQueueRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { template.deleteQueue(queueName) }
        thrown.code shouldBe SqsClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }
}
