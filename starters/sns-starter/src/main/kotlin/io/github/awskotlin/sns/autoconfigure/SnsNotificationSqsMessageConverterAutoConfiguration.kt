package io.github.awskotlin.sns.autoconfigure

import io.github.awskotlin.sns.SnsNotificationSqsMessageConverter
import io.github.awskotlin.sqs.SqsMessageConverter
import org.springframework.beans.factory.config.BeanPostProcessor
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean

/**
 * Wraps the application's [SqsMessageConverter] so `@SqsListener` / receive targets of type
 * [io.github.awskotlin.sns.SnsNotification] are parsed by [SnsNotificationSqsMessageConverter].
 *
 * Active only when [SqsMessageConverter] is on the classpath (SQS module present). Ordered
 * after the SQS auto-configuration by name so the converter bean exists before wrapping.
 * A user-provided [SnsNotificationSqsMessageConverter] is left unchanged.
 */
@AutoConfiguration(
    afterName = ["io.github.awskotlin.sqs.autoconfigure.SqsAutoConfiguration"]
)
@ConditionalOnClass(SqsMessageConverter::class)
class SnsNotificationSqsMessageConverterAutoConfiguration {
    companion object {
        // Static so registering this BeanPostProcessor does not force early instantiation of
        // the auto-configuration class itself.
        @Bean
        @ConditionalOnMissingBean(SnsNotificationConverterBeanPostProcessor::class)
        @JvmStatic
        fun snsNotificationConverterBeanPostProcessor(): BeanPostProcessor = SnsNotificationConverterBeanPostProcessor()
    }
}

/**
 * Replaces each [SqsMessageConverter] bean with [SnsNotificationSqsMessageConverter] wrapping
 * that bean, unless it is already an SNS-aware converter.
 */
class SnsNotificationConverterBeanPostProcessor : BeanPostProcessor {
    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        if (bean is SqsMessageConverter && bean !is SnsNotificationSqsMessageConverter) {
            return SnsNotificationSqsMessageConverter(bean)
        }
        return bean
    }
}
