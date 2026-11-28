package io.github.awskotlin.sns.autoconfigure

import aws.sdk.kotlin.services.sqs.SqsClient
import io.github.awskotlin.sns.SnsSqsFanOut
import io.github.awskotlin.sns.SnsTemplate
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean

/**
 * Wires declared [SnsSqsFanOut] bridges into a [SnsSqsFanOutInitializer].
 *
 * The SQS bridge is enabled only when an [SqsClient] bean is present (the SQS starter is on
 * the classpath and enabled); the SNS starter alone does not initialize fan-out. Ordered after
 * the SQS auto-configuration by name so the [ConditionalOnBean] check sees the SQS client
 * without a compile-time dependency on the SQS starter. Disable with
 * `awskotlin.sns.fanout.enabled=false`.
 */
@AutoConfiguration(
    after = [SnsAutoConfiguration::class],
    afterName = ["io.github.awskotlin.sqs.autoconfigure.SqsAutoConfiguration"],
)
@ConditionalOnClass(SqsClient::class)
@ConditionalOnBean(SqsClient::class)
@ConditionalOnProperty(
    prefix = "awskotlin.sns.fanout",
    name = ["enabled"],
    havingValue = "true",
    matchIfMissing = true,
)
class SnsSqsFanOutAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    fun snsSqsFanOutInitializer(
        sns: SnsTemplate,
        sqsClient: SqsClient,
        fanOuts: ObjectProvider<SnsSqsFanOut>,
    ): SnsSqsFanOutInitializer = SnsSqsFanOutInitializer(sns, sqsClient, fanOuts.orderedStream().toList())
}
