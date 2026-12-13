package io.github.awskotlin.sns.autoconfigure

import aws.sdk.kotlin.services.sns.SnsClient
import aws.smithy.kotlin.runtime.auth.awscredentials.CredentialsProvider
import aws.smithy.kotlin.runtime.net.url.Url
import io.github.awskotlin.core.AwsKotlinProperties
import io.github.awskotlin.core.autoconfigure.AwsKotlinAutoConfiguration
import io.github.awskotlin.model.KotlinxMessageConverter
import io.github.awskotlin.model.MessageConverter
import io.github.awskotlin.sns.SnsTemplate
import io.github.awskotlin.sns.TopicResolver
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean

/**
 * Auto-configuration for the AWS SDK for Kotlin SNS client, [TopicResolver] and
 * [SnsTemplate].
 *
 * Disabled by either `awskotlin.enabled=false` or `awskotlin.sns.enabled=false`
 * (both checked by the single property condition below). User-provided
 * [SnsClient]/[TopicResolver]/[SnsTemplate] beans always win. Optional
 * [SnsClientCustomizer] beans refine the auto-configured client without replacing it.
 */
@AutoConfiguration(after = [AwsKotlinAutoConfiguration::class])
@ConditionalOnClass(SnsClient::class)
@ConditionalOnProperty(
    prefix = "awskotlin",
    name = ["enabled", "sns.enabled"],
    havingValue = "true",
    matchIfMissing = true
)
@EnableConfigurationProperties(SnsProperties::class)
class SnsAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    fun snsClient(
        properties: AwsKotlinProperties,
        snsProperties: SnsProperties,
        credentialsProvider: CredentialsProvider,
        customizers: ObjectProvider<SnsClientCustomizer>
    ): SnsClient {
        val endpoint = snsProperties.endpoint ?: properties.endpoint
        return SnsClient {
            region = snsProperties.region ?: properties.region
            this.credentialsProvider = credentialsProvider
            endpoint?.let { endpointUrl = Url.parse(it) }
            customizers.orderedStream().forEach { it.customize(this) }
        }
    }

    @Bean
    @ConditionalOnMissingBean
    fun snsTopicResolver(client: SnsClient): TopicResolver = TopicResolver(client)

    @Bean
    @ConditionalOnMissingBean
    fun snsTemplate(
        client: SnsClient,
        topicResolver: TopicResolver,
        converter: ObjectProvider<MessageConverter>
    ): SnsTemplate = SnsTemplate(client, topicResolver, converter.getIfAvailable { KotlinxMessageConverter() })
}
