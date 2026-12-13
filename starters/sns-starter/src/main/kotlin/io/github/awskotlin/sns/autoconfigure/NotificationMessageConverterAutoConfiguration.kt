package io.github.awskotlin.sns.autoconfigure

import io.github.awskotlin.sns.NotificationMessageConverter
import io.github.awskotlin.sqs.MessageConverter
import org.springframework.beans.factory.config.BeanPostProcessor
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.context.annotation.Bean

/**
 * Wraps the application's [MessageConverter] so `@SqsListener` / receive targets of type
 * [io.github.awskotlin.sns.SnsNotification] are parsed by [NotificationMessageConverter].
 *
 * Active only when [MessageConverter] is on the classpath (SQS module present). Ordered
 * after the SQS auto-configuration by name so the converter bean exists before wrapping.
 * A user-provided [NotificationMessageConverter] is left unchanged.
 */
@AutoConfiguration(
    afterName = ["io.github.awskotlin.sqs.autoconfigure.SqsAutoConfiguration"]
)
@ConditionalOnClass(MessageConverter::class)
class NotificationMessageConverterAutoConfiguration {
    companion object {
        // Static so registering this BeanPostProcessor does not force early instantiation of
        // the auto-configuration class itself.
        @Bean
        @JvmStatic
        fun notificationMessageConverterBeanPostProcessor(): BeanPostProcessor =
            NotificationConverterBeanPostProcessor()

        /**
         * Replaces each [MessageConverter] bean with [NotificationMessageConverter] wrapping
         * that bean, unless it is already an SNS-aware converter.
         */
        private class NotificationConverterBeanPostProcessor : BeanPostProcessor {
            override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
                if (bean is MessageConverter && bean !is NotificationMessageConverter) {
                    return NotificationMessageConverter(bean)
                }
                return bean
            }
        }
    }
}
