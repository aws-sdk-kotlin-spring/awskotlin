package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.sdk.kotlin.services.sqs.model.GetQueueUrlRequest
import aws.sdk.kotlin.services.sqs.model.GetQueueUrlResponse
import aws.sdk.kotlin.services.sqs.model.QueueDoesNotExist
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.confirmVerified
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SqsQueueResolverTest {
    private val client = mockk<SqsClient>()
    private val resolver = SqsQueueResolver(client)
    private val queueUrl = "https://sqs.us-east-1.amazonaws.com/123456789012/orders"

    @Test
    fun `https URL passes through unchanged without SDK call`() = runTest {
        resolver.resolve(queueUrl) shouldBe queueUrl
        confirmVerified(client)
    }

    @Test
    fun `http URL passes through unchanged without SDK call`() = runTest {
        val url = "http://localhost:4566/000000000000/orders"
        resolver.resolve(url) shouldBe url
        confirmVerified(client)
    }

    @Test
    fun `queue name is resolved with getQueueUrl`() = runTest {
        val url = queueUrl
        val request = slot<GetQueueUrlRequest>()
        coEvery { client.getQueueUrl(capture(request)) } returns GetQueueUrlResponse { queueUrl = url }

        resolver.resolve("orders") shouldBe queueUrl
        request.captured.queueName shouldBe "orders"
    }

    @Test
    fun `successful name resolution is cached`() = runTest {
        val url = queueUrl
        coEvery { client.getQueueUrl(any<GetQueueUrlRequest>()) } returns GetQueueUrlResponse { queueUrl = url }

        resolver.resolve("orders") shouldBe queueUrl
        resolver.resolve("orders") shouldBe queueUrl

        coVerify(exactly = 1) { client.getQueueUrl(any<GetQueueUrlRequest>()) }
    }

    @Test
    fun `invalidate drops a cached name so the next resolve re-queries`() = runTest {
        val url = queueUrl
        coEvery { client.getQueueUrl(any<GetQueueUrlRequest>()) } returns GetQueueUrlResponse { queueUrl = url }

        resolver.resolve("orders") shouldBe queueUrl
        resolver.invalidate("orders")
        resolver.resolve("orders") shouldBe queueUrl

        coVerify(exactly = 2) { client.getQueueUrl(any<GetQueueUrlRequest>()) }
    }

    @Test
    fun `QueueDoesNotExist maps to SqsClientException NOT_FOUND with cause`() = runTest {
        val failure = QueueDoesNotExist { message = "queue does not exist" }
        coEvery { client.getQueueUrl(any<GetQueueUrlRequest>()) } throws failure

        val thrown = shouldThrow<SqsClientException> { resolver.resolve("missing") }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `missing queueUrl in response maps to SqsClientException NOT_FOUND`() = runTest {
        coEvery { client.getQueueUrl(any<GetQueueUrlRequest>()) } returns GetQueueUrlResponse { }

        val thrown = shouldThrow<SqsClientException> { resolver.resolve("missing") }
        thrown.code shouldBe SqsClientException.Code.NOT_FOUND
    }

    @Test
    fun `FIFO queue name is resolved with getQueueUrl`() = runTest {
        val fifoUrl = "$queueUrl.fifo"
        val request = slot<GetQueueUrlRequest>()
        coEvery { client.getQueueUrl(capture(request)) } returns GetQueueUrlResponse { queueUrl = fifoUrl }

        resolver.resolve("orders.fifo") shouldBe fifoUrl
        request.captured.queueName shouldBe "orders.fifo"
    }

    @Test
    fun `FIFO queue URL passes through unchanged without SDK call`() = runTest {
        val fifoUrl = "$queueUrl.fifo"
        resolver.resolve(fifoUrl) shouldBe fifoUrl
        confirmVerified(client)
    }
}
