package io.github.awskotlin.sns

import io.github.awskotlin.sqs.KotlinxSqsMessageConverter
import io.github.awskotlin.sqs.SqsClientException
import io.github.awskotlin.sqs.SqsMessageConverter
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class SnsNotificationSqsMessageConverterTest {
    private val topicArn = "arn:aws:sns:us-east-1:123456789012:my-topic"

    private val envelope =
        """
        {
          "Type": "Notification",
          "MessageId": "msg-1",
          "TopicArn": "$topicArn",
          "Message": "hello",
          "Subject": "greeting"
        }
        """.trimIndent()

    @Test
    fun `fromBody parses SnsNotification via the SNS envelope parser`() {
        val delegate = mockk<SqsMessageConverter>()
        val converter = SnsNotificationSqsMessageConverter(delegate)

        val notification = converter.fromBody(envelope, SnsNotification::class.java)

        notification shouldBe
            SnsNotification(
                type = SnsNotificationType.Notification,
                messageId = "msg-1",
                topicArn = topicArn,
                message = "hello",
                subject = "greeting"
            )
        verify(exactly = 0) { delegate.fromBody(any(), any<Class<*>>()) }
    }

    @Test
    fun `fromBody delegates non-SnsNotification types`() {
        val delegate = KotlinxSqsMessageConverter()
        val converter = SnsNotificationSqsMessageConverter(delegate)

        converter.fromBody("plain", String::class.java) shouldBe "plain"
    }

    @Test
    fun `fromBody wraps parse failures as SqsClientException CONVERSION`() {
        val converter = SnsNotificationSqsMessageConverter(mockk())

        val thrown =
            shouldThrow<SqsClientException> {
                converter.fromBody("{not json", SnsNotification::class.java)
            }

        thrown.code shouldBe SqsClientException.Code.CONVERSION
        thrown.cause.shouldBeInstanceOf<SnsClientException>()
    }

    @Test
    fun `toBody always delegates`() {
        val delegate = mockk<SqsMessageConverter>()
        every { delegate.toBody("hello") } returns "hello"
        val converter = SnsNotificationSqsMessageConverter(delegate)

        converter.toBody("hello") shouldBe "hello"
        verify(exactly = 1) { delegate.toBody("hello") }
    }
}
