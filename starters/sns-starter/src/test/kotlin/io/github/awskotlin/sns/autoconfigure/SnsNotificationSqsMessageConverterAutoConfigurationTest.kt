package io.github.awskotlin.sns.autoconfigure

import io.github.awskotlin.sns.SnsNotification
import io.github.awskotlin.sns.SnsNotificationSqsMessageConverter
import io.github.awskotlin.sns.SnsNotificationType
import io.github.awskotlin.sqs.KotlinxSqsMessageConverter
import io.github.awskotlin.sqs.SqsMessageConverter
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class SnsNotificationSqsMessageConverterAutoConfigurationTest {
    private val runner =
        ApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(SnsNotificationSqsMessageConverterAutoConfiguration::class.java)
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
    fun `wraps a SqsMessageConverter bean so SnsNotification fromBody works`() {
        runner.withUserConfiguration(DelegateConverterConfiguration::class.java).run { context ->
            val converter = context.getBean(SqsMessageConverter::class.java)
            converter.shouldBeInstanceOf<SnsNotificationSqsMessageConverter>()
            context.getBeanNamesForType(SnsNotificationConverterBeanPostProcessor::class.java).size shouldBe 1

            val notification = converter.fromBody(envelope, SnsNotification::class.java)
            notification.type shouldBe SnsNotificationType.Notification
            notification.messageId shouldBe "msg-1"
            notification.message shouldBe "hello"
        }
    }

    @Test
    fun `does not re-wrap a user SnsNotificationSqsMessageConverter bean`() {
        runner.withUserConfiguration(UserSnsConverterConfiguration::class.java).run { context ->
            val converter = context.getBean(SqsMessageConverter::class.java)
            converter.shouldBeInstanceOf<SnsNotificationSqsMessageConverter>()
            converter shouldBeSameInstanceAs context.getBean("userSnsConverter")
        }
    }
}

@Configuration(proxyBeanMethods = false)
class DelegateConverterConfiguration {
    @Bean
    fun sqsMessageConverter(): SqsMessageConverter = KotlinxSqsMessageConverter()
}

@Configuration(proxyBeanMethods = false)
class UserSnsConverterConfiguration {
    @Bean
    fun userSnsConverter(): SqsMessageConverter = SnsNotificationSqsMessageConverter(KotlinxSqsMessageConverter())
}
