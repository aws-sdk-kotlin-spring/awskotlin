package io.github.awskotlin.sqs.autoconfigure

import aws.sdk.kotlin.services.sqs.SqsClient
import aws.smithy.kotlin.runtime.auth.awscredentials.CredentialsProvider
import aws.smithy.kotlin.runtime.net.url.Url
import io.github.awskotlin.core.AwsKotlinProperties
import io.github.awskotlin.core.autoconfigure.AwsKotlinAutoConfiguration
import io.github.awskotlin.model.KotlinxMessageConverter
import io.github.awskotlin.model.MessageConverter
import io.github.awskotlin.sqs.QueueResolver
import io.github.awskotlin.sqs.SqsTemplate
import io.github.awskotlin.sqs.listener.ListenerAnnotationRegistrar
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.ConfigurationPropertiesBinding
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean

/**
 * Auto-configuration for the AWS SDK for Kotlin SQS client, [SqsTemplate] and the
 * [ListenerAnnotationRegistrar] that runs `@SqsListener` methods.
 *
 * Disabled by either `awskotlin.enabled=false` or `awskotlin.sqs.enabled=false`
 * (both checked by the single property condition below). User-provided
 * [SqsClient]/[MessageConverter]/[QueueResolver]/[SqsTemplate]/
 * [ListenerAnnotationRegistrar] beans always win. Optional [SqsClientCustomizer]
 * beans refine the auto-configured client without replacing it.
 *
 * The default [MessageConverter] is [KotlinxMessageConverter] unless Jackson
 * auto-configuration already registered a converter (preferred-json-mapper is jackson
 * and a `JsonMapper` bean exists). That Jackson config is ordered before this class.
 */
@AutoConfiguration(after = [AwsKotlinAutoConfiguration::class])
@ConditionalOnClass(SqsClient::class)
@ConditionalOnProperty(
    prefix = "awskotlin",
    name = ["enabled", "sqs.enabled"],
    havingValue = "true",
    matchIfMissing = true
)
@EnableConfigurationProperties(SqsProperties::class)
class SqsAutoConfiguration {
    // Boot's binder erases non-null kotlin.time.Duration (a value class) constructor
    // parameters to long, so binding needs this annotation-scoped converter rather than
    // a plain Converter<String, Duration>. See KotlinDurationConverter.
    @Bean
    @ConfigurationPropertiesBinding
    fun kotlinDurationConverter(): KotlinDurationConverter = KotlinDurationConverter()

    @Bean
    @ConditionalOnMissingBean
    fun sqsClient(
        properties: AwsKotlinProperties,
        sqsProperties: SqsProperties,
        credentialsProvider: CredentialsProvider,
        customizers: ObjectProvider<SqsClientCustomizer>
    ): SqsClient {
        val endpoint = sqsProperties.endpoint ?: properties.endpoint
        return SqsClient {
            region = sqsProperties.region ?: properties.region
            this.credentialsProvider = credentialsProvider
            endpoint?.let { endpointUrl = Url.parse(it) }
            customizers.orderedStream().forEach { it.customize(this) }
        }
    }

    @Bean
    @ConditionalOnMissingBean
    fun sqsMessageConverter(): MessageConverter = KotlinxMessageConverter()

    @Bean
    @ConditionalOnMissingBean
    fun sqsQueueResolver(client: SqsClient): QueueResolver = QueueResolver(client)

    @Bean
    @ConditionalOnMissingBean
    fun sqsTemplate(client: SqsClient, converter: MessageConverter, queueResolver: QueueResolver): SqsTemplate =
        SqsTemplate(client, converter, queueResolver)

    companion object {
        // Static (companion + @JvmStatic) so registering this BeanPostProcessor/SmartLifecycle
        // does not force early instantiation of the auto-configuration class itself.
        // autoStartup=false prevents automatic polling; the registrar can still be started manually.
        @Bean
        @ConditionalOnMissingBean
        @JvmStatic
        fun sqsListenerAnnotationRegistrar(
            template: SqsTemplate,
            queueResolver: QueueResolver,
            properties: SqsProperties
        ): ListenerAnnotationRegistrar = ListenerAnnotationRegistrar(
            template = template,
            queueResolver = queueResolver,
            autoStartup = properties.listener.autoStartup,
            maxConcurrentMessages = properties.listener.maxConcurrentMessages,
            pollTime = properties.listener.pollTime,
            shutdownTimeout = properties.listener.shutdownTimeout
        )
    }
}
