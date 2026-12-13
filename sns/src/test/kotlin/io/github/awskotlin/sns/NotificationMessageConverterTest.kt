package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import io.github.awskotlin.sqs.KotlinxMessageConverter
import io.github.awskotlin.sqs.MessageConverter
import io.github.awskotlin.sqs.SqsClientException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Test

@Serializable
private data class OrderPayload(val orderId: Int)

class NotificationMessageConverterTest {
    private val topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic"
    private val converter = NotificationMessageConverter(KotlinxMessageConverter())

    private fun parse(body: String): SnsNotification = converter.fromBody(body, SnsNotification::class.java)

    @Test
    fun `fromBody parses SnsNotification envelope with all fields`() {
        val body =
            """
            {
              "Type": "Notification",
              "MessageId": "msg-1",
              "TopicArn": "$topicArn",
              "Message": "hello fan-out",
              "Subject": "greeting",
              "Timestamp": "2026-01-01T00:00:00.000Z",
              "SignatureVersion": "1",
              "Signature": "c2lnbmF0dXJl",
              "SigningCertURL": "https://sns.us-east-1.amazonaws.com/cert.pem",
              "UnsubscribeURL": "https://sns.us-east-1.amazonaws.com/?Action=Unsubscribe"
            }
            """.trimIndent()

        val notification = parse(body)

        notification shouldBe
            SnsNotification(
                type = NotificationType.Notification,
                messageId = "msg-1",
                topicArn = topicArn,
                message = "hello fan-out",
                subject = "greeting",
                timestamp = "2026-01-01T00:00:00.000Z",
                signatureVersion = "1",
                signature = "c2lnbmF0dXJl",
                signingCertUrl = "https://sns.us-east-1.amazonaws.com/cert.pem",
                unsubscribeUrl = "https://sns.us-east-1.amazonaws.com/?Action=Unsubscribe"
            )
        notification.token.shouldBeNull()
        notification.sequenceNumber.shouldBeNull()
        notification.messageAttributes shouldBe emptyMap()
    }

    @Test
    fun `fromBody parses SubscriptionConfirmation envelope with Token`() {
        val body =
            """
            {
              "Type": "SubscriptionConfirmation",
              "MessageId": "msg-2",
              "TopicArn": "$topicArn",
              "Message": "You have chosen to subscribe to the topic",
              "Token": "confirm-token",
              "SubscribeURL": "https://sns.us-east-1.amazonaws.com/?Action=ConfirmSubscription",
              "Timestamp": "2026-01-01T00:00:00.000Z"
            }
            """.trimIndent()

        val notification = parse(body)

        notification.type shouldBe NotificationType.SubscriptionConfirmation
        notification.messageId shouldBe "msg-2"
        notification.topicArn shouldBe topicArn
        notification.token shouldBe "confirm-token"
        notification.subject.shouldBeNull()
    }

    @Test
    fun `fromBody parses UnsubscribeConfirmation envelope`() {
        val body =
            """
            {
              "Type": "UnsubscribeConfirmation",
              "MessageId": "msg-3",
              "TopicArn": "$topicArn",
              "Message": "You have chosen to deactivate subscription",
              "Token": "unsubscribe-token"
            }
            """.trimIndent()

        val notification = parse(body)

        notification.type shouldBe NotificationType.UnsubscribeConfirmation
        notification.token shouldBe "unsubscribe-token"
    }

    @Test
    fun `unknown fields are ignored`() {
        val body =
            """
            {
              "Type": "Notification",
              "MessageId": "msg-4",
              "TopicArn": "$topicArn",
              "Message": "payload",
              "SomethingNew": {"nested": true}
            }
            """.trimIndent()

        val notification = parse(body)

        notification.message shouldBe "payload"
        notification.subject.shouldBeNull()
        notification.messageAttributes shouldBe emptyMap()
    }

    @Test
    fun `fromBody parses MessageAttributes and SequenceNumber`() {
        val body =
            """
            {
              "Type": "Notification",
              "MessageId": "msg-attrs",
              "TopicArn": "$topicArn",
              "Message": "{\"orderId\":42}",
              "SequenceNumber": "100",
              "MessageAttributes": {
                "eventType": {"Type": "String", "Value": "order.created"},
                "count": {"Type": "Number", "Value": "3"},
                "blob": {"Type": "Binary", "Value": "aGk="}
              }
            }
            """.trimIndent()

        val notification = parse(body)

        notification.sequenceNumber shouldBe "100"
        notification.messageAttributes shouldBe
            mapOf(
                "eventType" to
                    MessageAttributeValue {
                        dataType = "String"
                        stringValue = "order.created"
                    },
                "count" to
                    MessageAttributeValue {
                        dataType = "Number"
                        stringValue = "3"
                    },
                "blob" to
                    MessageAttributeValue {
                        dataType = "Binary"
                        binaryValue = "hi".encodeToByteArray()
                    }
            )
    }

    @Test
    fun `decodeMessage deserializes JSON payload`() {
        val body =
            """
            {
              "Type": "Notification",
              "MessageId": "msg-json",
              "TopicArn": "$topicArn",
              "Message": "{\"orderId\":7}"
            }
            """.trimIndent()

        val order = parse(body).decodeMessage<OrderPayload>()
        order.orderId shouldBe 7
    }

    @Test
    fun `decodeMessage failure throws CONVERSION`() {
        val body =
            """
            {
              "Type": "Notification",
              "MessageId": "msg-bad",
              "TopicArn": "$topicArn",
              "Message": "not-json"
            }
            """.trimIndent()

        val thrown =
            shouldThrow<SnsClientException> {
                parse(body).decodeMessage<OrderPayload>()
            }
        thrown.code shouldBe SnsClientException.Code.CONVERSION
    }

    @Test
    fun `minimal SnsNotification leaves optional fields null`() {
        val body =
            """
            {"Type":"Notification","MessageId":"msg-5","TopicArn":"$topicArn","Message":"only-required"}
            """.trimIndent()

        val notification = parse(body)

        notification.type shouldBe NotificationType.Notification
        notification.subject.shouldBeNull()
        notification.timestamp.shouldBeNull()
        notification.signatureVersion.shouldBeNull()
        notification.signature.shouldBeNull()
        notification.signingCertUrl.shouldBeNull()
        notification.unsubscribeUrl.shouldBeNull()
        notification.token.shouldBeNull()
    }

    @Test
    fun `missing Type throws CONVERSION with PARSE cause`() {
        val body = """{"MessageId":"m","TopicArn":"$topicArn","Message":"x"}"""

        val thrown = shouldThrow<SqsClientException> { parse(body) }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        val cause = thrown.cause.shouldNotBeNull().shouldBeInstanceOf<SnsClientException>()
        cause.code shouldBe SnsClientException.Code.PARSE
        cause.message.shouldNotBeNull() shouldContain "Type"
    }

    @Test
    fun `unknown Type throws CONVERSION with PARSE cause`() {
        val body = """{"Type":"Bogus","MessageId":"m","TopicArn":"$topicArn","Message":"x"}"""

        val thrown = shouldThrow<SqsClientException> { parse(body) }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        val cause = thrown.cause.shouldNotBeNull().shouldBeInstanceOf<SnsClientException>()
        cause.code shouldBe SnsClientException.Code.PARSE
        cause.message.shouldNotBeNull() shouldContain "Bogus"
    }

    @Test
    fun `missing required fields throw CONVERSION with PARSE cause`() {
        val fields =
            mapOf(
                "MessageId" to """{"Type":"Notification","TopicArn":"$topicArn","Message":"x"}""",
                "TopicArn" to """{"Type":"Notification","MessageId":"m","Message":"x"}""",
                "Message" to """{"Type":"Notification","MessageId":"m","TopicArn":"$topicArn"}"""
            )

        fields.forEach { (field, body) ->
            val thrown = shouldThrow<SqsClientException> { parse(body) }
            thrown.code shouldBe SqsClientException.Code.CONVERSION
            val cause = thrown.cause.shouldNotBeNull().shouldBeInstanceOf<SnsClientException>()
            cause.code shouldBe SnsClientException.Code.PARSE
            cause.message.shouldNotBeNull() shouldContain field
        }
    }

    @Test
    fun `non-string required field throws CONVERSION with PARSE cause`() {
        val body = """{"Type":"Notification","MessageId":42,"TopicArn":"$topicArn","Message":"x"}"""

        val thrown = shouldThrow<SqsClientException> { parse(body) }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        val cause = thrown.cause.shouldNotBeNull().shouldBeInstanceOf<SnsClientException>()
        cause.code shouldBe SnsClientException.Code.PARSE
        cause.message.shouldNotBeNull() shouldContain "MessageId"
    }

    @Test
    fun `invalid JSON throws CONVERSION with PARSE and serialization cause`() {
        val thrown = shouldThrow<SqsClientException> { parse("{not json") }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        val cause = thrown.cause.shouldNotBeNull().shouldBeInstanceOf<SnsClientException>()
        cause.code shouldBe SnsClientException.Code.PARSE
        cause.cause.shouldNotBeNull().shouldBeInstanceOf<SerializationException>()
    }

    @Test
    fun `non-object JSON throws CONVERSION with PARSE cause`() {
        listOf("[1,2,3]", "\"just a string\"", "null").forEach { body ->
            val thrown = shouldThrow<SqsClientException> { parse(body) }
            thrown.code shouldBe SqsClientException.Code.CONVERSION
            thrown.cause.shouldNotBeNull().shouldBeInstanceOf<SnsClientException>()
                .code shouldBe SnsClientException.Code.PARSE
        }
    }

    @Test
    fun `fromBody does not call delegate for SnsNotification`() {
        val delegate = mockk<MessageConverter>()
        val notification =
            NotificationMessageConverter(delegate).fromBody(
                """
                {
                  "Type": "Notification",
                  "MessageId": "msg-1",
                  "TopicArn": "$topicArn",
                  "Message": "hello",
                  "Subject": "greeting"
                }
                """.trimIndent(),
                SnsNotification::class.java
            )

        notification.message shouldBe "hello"
        verify(exactly = 0) { delegate.fromBody(any(), any<Class<*>>()) }
    }

    @Test
    fun `fromBody delegates non-SnsNotification types`() {
        converter.fromBody("plain", String::class.java) shouldBe "plain"
    }

    @Test
    fun `toBody always delegates`() {
        val delegate = mockk<MessageConverter>()
        every { delegate.toBody("hello") } returns "hello"
        val wrapping = NotificationMessageConverter(delegate)

        wrapping.toBody("hello") shouldBe "hello"
        verify(exactly = 1) { delegate.toBody("hello") }
    }
}
