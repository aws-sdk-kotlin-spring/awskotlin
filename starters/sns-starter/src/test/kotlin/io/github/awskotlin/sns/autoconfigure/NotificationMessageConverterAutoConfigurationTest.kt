package io.github.awskotlin.sns.autoconfigure

import io.github.awskotlin.sns.NotificationMessageConverter
import io.github.awskotlin.sns.NotificationType
import io.github.awskotlin.sns.SnsNotification
import io.github.awskotlin.sqs.KotlinxMessageConverter
import io.github.awskotlin.sqs.MessageConverter
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class NotificationMessageConverterAutoConfigurationTest {
    private val runner =
        ApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(NotificationMessageConverterAutoConfiguration::class.java)
        )

    private val envelope =
        """
        {
          "Type": "Notification",
          "MessageId": "msg-1",
          "TopicArn": "arn:aws:sns:us-east-1:123456789012:my-topic",
          "Message": "hello"
        }
        """.trimIndent()

    @Test
    fun `wraps a MessageConverter bean so SnsNotification fromBody works`() {
        runner.withUserConfiguration(DelegateConverterConfiguration::class.java).run { context ->
            val converter = context.getBean(MessageConverter::class.java)
            converter.shouldBeInstanceOf<NotificationMessageConverter>()

            val notification = converter.fromBody(envelope, SnsNotification::class.java)
            notification.type shouldBe NotificationType.Notification
            notification.messageId shouldBe "msg-1"
            notification.message shouldBe "hello"
        }
    }

    @Test
    fun `does not re-wrap a user NotificationMessageConverter bean`() {
        runner.withUserConfiguration(UserSnsConverterConfiguration::class.java).run { context ->
            val converter = context.getBean(MessageConverter::class.java)
            converter.shouldBeInstanceOf<NotificationMessageConverter>()
            converter shouldBeSameInstanceAs context.getBean("userSnsConverter")
        }
    }
}

@Configuration(proxyBeanMethods = false)
class DelegateConverterConfiguration {
    @Bean
    fun sqsMessageConverter(): MessageConverter = KotlinxMessageConverter()
}

@Configuration(proxyBeanMethods = false)
class UserSnsConverterConfiguration {
    @Bean
    fun userSnsConverter(): MessageConverter = NotificationMessageConverter(KotlinxMessageConverter())
}
