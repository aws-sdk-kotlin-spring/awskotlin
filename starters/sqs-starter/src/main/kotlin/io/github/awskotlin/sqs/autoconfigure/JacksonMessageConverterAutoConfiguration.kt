package io.github.awskotlin.sqs.autoconfigure

import aws.sdk.kotlin.services.sqs.SqsClient
import io.github.awskotlin.core.autoconfigure.AwsKotlinAutoConfiguration
import io.github.awskotlin.model.JacksonMessageConverter
import io.github.awskotlin.model.MessageConverter
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Conditional
import tools.jackson.databind.json.JsonMapper

/**
 * Registers [JacksonMessageConverter] when Boot prefers Jackson and a [JsonMapper]
 * bean is available. Runs before [SqsAutoConfiguration] so the kotlinx default converter
 * sees an existing [MessageConverter] bean and skips.
 *
 * Selection mirrors Boot HTTP preferred-json-mapper (converters, then codecs; unset means
 * jackson) and requires a live [JsonMapper] bean so `spring.jackson.*` customizations apply.
 */
@AutoConfiguration(
    before = [SqsAutoConfiguration::class],
    after = [AwsKotlinAutoConfiguration::class],
    afterName = ["org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration"]
)
@ConditionalOnClass(SqsClient::class, JsonMapper::class)
@ConditionalOnProperty(
    prefix = "awskotlin",
    name = ["enabled", "sqs.enabled"],
    havingValue = "true",
    matchIfMissing = true
)
@Conditional(OnPreferredJsonMapperJacksonCondition::class)
@ConditionalOnBean(JsonMapper::class)
class JacksonMessageConverterAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(MessageConverter::class)
    fun sqsMessageConverter(jsonMapper: JsonMapper): MessageConverter = JacksonMessageConverter(jsonMapper)
}
