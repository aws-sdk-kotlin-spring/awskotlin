package io.github.awskotlin.sqs.autoconfigure

import aws.sdk.kotlin.runtime.auth.credentials.StaticCredentialsProvider
import aws.sdk.kotlin.services.sqs.SqsClient
import io.github.awskotlin.core.autoconfigure.AwsKotlinAutoConfiguration
import io.github.awskotlin.model.JacksonMessageConverter
import io.github.awskotlin.model.KotlinxMessageConverter
import io.github.awskotlin.model.MessageConverter
import io.github.awskotlin.sqs.QueueResolver
import io.github.awskotlin.sqs.SqsTemplate
import io.github.awskotlin.sqs.listener.ListenerAnnotationRegistrar
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import kotlin.time.Duration.Companion.seconds

class SqsAutoConfigurationTest {
    private val runner =
        ApplicationContextRunner().withConfiguration(
            AutoConfigurations.of(
                AwsKotlinAutoConfiguration::class.java,
                JacksonMessageConverterAutoConfiguration::class.java,
                SqsAutoConfiguration::class.java
            )
        )

    @Test
    fun `default context provides SQS beans with static credentials and region`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.access-key-id=test-access-key",
            "awskotlin.secret-access-key=test-secret-key"
        ).run { context ->
            context.getBeanNamesForType(SqsClient::class.java).size shouldBe 1
            context.getBeanNamesForType(MessageConverter::class.java).size shouldBe 1
            context.getBeanNamesForType(QueueResolver::class.java).size shouldBe 1
            context.getBeanNamesForType(SqsTemplate::class.java).size shouldBe 1
            context.getBeanNamesForType(SqsProperties::class.java).size shouldBe 1
            context.getBeanNamesForType(ListenerAnnotationRegistrar::class.java).size shouldBe 1
            val client = context.getBean(SqsClient::class.java)
            client.config.region shouldBe "us-east-1"
            client.config.credentialsProvider.shouldBeInstanceOf<StaticCredentialsProvider>()
            context.getBean(MessageConverter::class.java).shouldBeInstanceOf<KotlinxMessageConverter>()
        }
    }

    @Test
    fun `awskotlin enabled=false removes the beans`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.enabled=false"
        ).run { context ->
            context.getBeanNamesForType(SqsClient::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(MessageConverter::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(QueueResolver::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(SqsTemplate::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(SqsProperties::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(ListenerAnnotationRegistrar::class.java).isEmpty() shouldBe true
        }
    }

    @Test
    fun `awskotlin sqs enabled=false removes the beans`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.sqs.enabled=false"
        ).run { context ->
            context.getBeanNamesForType(SqsClient::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(MessageConverter::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(QueueResolver::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(SqsTemplate::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(SqsProperties::class.java).isEmpty() shouldBe true
            context.getBeanNamesForType(ListenerAnnotationRegistrar::class.java).isEmpty() shouldBe true
        }
    }

    @Test
    fun `user SqsClient bean wins`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(UserSqsClientConfiguration::class.java).run { context ->
            context.getBeanNamesForType(SqsClient::class.java).size shouldBe 1
            val userBean = context.getBean("userSqsClient")
            context.getBean(SqsClient::class.java) shouldBeSameInstanceAs userBean
            context.getBeanNamesForType(SqsTemplate::class.java).size shouldBe 1
        }
    }

    @Test
    fun `SqsClientCustomizer is applied to the auto-configured client`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.access-key-id=test-access-key",
            "awskotlin.secret-access-key=test-secret-key"
        ).withUserConfiguration(SqsClientCustomizerConfiguration::class.java).run { context ->
            context.getBean(SqsClient::class.java).config.applicationId shouldBe "sqs-customizer-test"
        }
    }

    @Test
    fun `user MessageConverter bean wins`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(UserMessageConverterConfiguration::class.java).run { context ->
            context.getBeanNamesForType(MessageConverter::class.java).size shouldBe 1
            val userBean = context.getBean("userMessageConverter")
            context.getBean(MessageConverter::class.java) shouldBeSameInstanceAs userBean
            context.getBeanNamesForType(SqsTemplate::class.java).size shouldBe 1
        }
    }

    @Test
    fun `JsonMapper bean with preferred jackson selects JacksonMessageConverter`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(JsonMapperConfiguration::class.java).run { context ->
            context.getBeanNamesForType(MessageConverter::class.java).size shouldBe 1
            context.getBean(MessageConverter::class.java).shouldBeInstanceOf<JacksonMessageConverter>()
        }
    }

    @Test
    fun `explicit preferred jackson with JsonMapper selects JacksonMessageConverter`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "spring.http.converters.preferred-json-mapper=jackson"
        ).withUserConfiguration(JsonMapperConfiguration::class.java).run { context ->
            context.getBean(MessageConverter::class.java).shouldBeInstanceOf<JacksonMessageConverter>()
        }
    }

    @Test
    fun `codecs preferred jackson with JsonMapper selects JacksonMessageConverter`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "spring.http.codecs.preferred-json-mapper=jackson"
        ).withUserConfiguration(JsonMapperConfiguration::class.java).run { context ->
            context.getBean(MessageConverter::class.java).shouldBeInstanceOf<JacksonMessageConverter>()
        }
    }

    @Test
    fun `non-jackson preferred mapper keeps KotlinxMessageConverter despite JsonMapper`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "spring.http.converters.preferred-json-mapper=gson"
        ).withUserConfiguration(JsonMapperConfiguration::class.java).run { context ->
            context.getBean(MessageConverter::class.java).shouldBeInstanceOf<KotlinxMessageConverter>()
        }
    }

    @Test
    fun `user MessageConverter bean wins over Jackson auto-config`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(
            JsonMapperConfiguration::class.java,
            UserMessageConverterConfiguration::class.java
        ).run { context ->
            context.getBeanNamesForType(MessageConverter::class.java).size shouldBe 1
            val userBean = context.getBean("userMessageConverter")
            context.getBean(MessageConverter::class.java) shouldBeSameInstanceAs userBean
        }
    }

    @Test
    fun `user QueueResolver bean wins`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(UserQueueResolverConfiguration::class.java).run { context ->
            context.getBeanNamesForType(QueueResolver::class.java).size shouldBe 1
            val userBean = context.getBean("userQueueResolver")
            context.getBean(QueueResolver::class.java) shouldBeSameInstanceAs userBean
            context.getBeanNamesForType(SqsTemplate::class.java).size shouldBe 1
        }
    }

    @Test
    fun `user SqsTemplate bean wins`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(UserSqsTemplateConfiguration::class.java).run { context ->
            context.getBeanNamesForType(SqsTemplate::class.java).size shouldBe 1
            val userBean = context.getBean("userSqsTemplate")
            context.getBean(SqsTemplate::class.java) shouldBeSameInstanceAs userBean
        }
    }

    @Test
    fun `sqs region and endpoint override the global values`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.endpoint=http://global:4566",
            "awskotlin.sqs.region=eu-west-1",
            "awskotlin.sqs.endpoint=http://localhost:4566",
            "awskotlin.access-key-id=test-access-key",
            "awskotlin.secret-access-key=test-secret-key"
        ).run { context ->
            val config = context.getBean(SqsClient::class.java).config
            config.region shouldBe "eu-west-1"
            config.endpointUrl?.toString() shouldBe "http://localhost:4566"
            val properties = context.getBean(SqsProperties::class.java)
            properties.region shouldBe "eu-west-1"
            properties.endpoint shouldBe "http://localhost:4566"
        }
    }

    @Test
    fun `global endpoint override is used when sqs endpoint is unset`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.endpoint=http://localhost:4566",
            "awskotlin.access-key-id=test-access-key",
            "awskotlin.secret-access-key=test-secret-key"
        ).run { context ->
            context.getBean(SqsClient::class.java).config.endpointUrl?.toString() shouldBe "http://localhost:4566"
        }
    }

    @Test
    fun `listener properties have sensible defaults`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).run { context ->
            val listener = context.getBean(SqsProperties::class.java).listener
            listener.autoStartup shouldBe true
            listener.maxConcurrentMessages shouldBe 10
            listener.pollTime shouldBe 10.seconds
            listener.shutdownTimeout shouldBe 20.seconds
        }
    }

    @Test
    fun `custom listener values bind`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.sqs.listener.auto-startup=false",
            "awskotlin.sqs.listener.max-concurrent-messages=5",
            "awskotlin.sqs.listener.poll-time=5s",
            "awskotlin.sqs.listener.shutdown-timeout=30s"
        ).run { context ->
            val listener = context.getBean(SqsProperties::class.java).listener
            listener.autoStartup shouldBe false
            listener.maxConcurrentMessages shouldBe 5
            listener.pollTime shouldBe 5.seconds
            listener.shutdownTimeout shouldBe 30.seconds
        }
    }

    @Test
    fun `listener durations also accept ISO-8601 format`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.sqs.listener.poll-time=PT2S",
            "awskotlin.sqs.listener.shutdown-timeout=PT1M"
        ).run { context ->
            val listener = context.getBean(SqsProperties::class.java).listener
            listener.pollTime shouldBe 2.seconds
            listener.shutdownTimeout shouldBe 60.seconds
        }
    }

    @Test
    fun `user ListenerAnnotationRegistrar bean wins`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).withUserConfiguration(UserSqsListenerRegistrarConfiguration::class.java).run { context ->
            context.getBeanNamesForType(ListenerAnnotationRegistrar::class.java).size shouldBe 1
            val userBean = context.getBean("userSqsListenerRegistrar")
            context.getBean(ListenerAnnotationRegistrar::class.java) shouldBeSameInstanceAs userBean
        }
    }

    @Test
    fun `default listener config maps into the registrar`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1"
        ).run { context ->
            val registrar = context.getBean(ListenerAnnotationRegistrar::class.java)
            registrar.isAutoStartup shouldBe true
            registrar.maxConcurrentMessages() shouldBe 10
            registrar.pollTime() shouldBe 10.seconds
            registrar.shutdownTimeout() shouldBe 20.seconds
        }
    }

    @Test
    fun `custom listener properties map into the registrar and autoStartup=false prevents polling`() {
        runner.withPropertyValues(
            "awskotlin.region=us-east-1",
            "awskotlin.sqs.listener.auto-startup=false",
            "awskotlin.sqs.listener.max-concurrent-messages=5",
            "awskotlin.sqs.listener.poll-time=5s",
            "awskotlin.sqs.listener.shutdown-timeout=30s"
        ).run { context ->
            val registrar = context.getBean(ListenerAnnotationRegistrar::class.java)
            registrar.maxConcurrentMessages() shouldBe 5
            registrar.pollTime() shouldBe 5.seconds
            registrar.shutdownTimeout() shouldBe 30.seconds
            // autoStartup=false: the refreshed context did not start the registrar...
            registrar.isAutoStartup shouldBe false
            registrar.isRunning shouldBe false
            // ...but manual start still works (no endpoints registered, so no AWS calls).
            registrar.start()
            registrar.isRunning shouldBe true
            registrar.stop()
            registrar.isRunning shouldBe false
        }
    }
}

@Configuration(proxyBeanMethods = false)
class JsonMapperConfiguration {
    @Bean
    fun jsonMapper(): JsonMapper = JsonMapper.builder()
        .addModule(kotlinModule())
        .build()
}

@Configuration(proxyBeanMethods = false)
class UserSqsClientConfiguration {
    @Bean
    fun userSqsClient(): SqsClient = mockk(relaxed = true)
}

@Configuration(proxyBeanMethods = false)
class SqsClientCustomizerConfiguration {
    @Bean
    fun sqsClientCustomizer(): SqsClientCustomizer =
        SqsClientCustomizer { builder -> builder.applicationId = "sqs-customizer-test" }
}

@Configuration(proxyBeanMethods = false)
class UserMessageConverterConfiguration {
    @Bean
    fun userMessageConverter(): MessageConverter = mockk(relaxed = true)
}

@Configuration(proxyBeanMethods = false)
class UserQueueResolverConfiguration {
    @Bean
    fun userQueueResolver(): QueueResolver = QueueResolver(mockk(relaxed = true))
}

@Configuration(proxyBeanMethods = false)
class UserSqsTemplateConfiguration {
    @Bean
    fun userSqsTemplate(): SqsTemplate = SqsTemplate(mockk(relaxed = true))
}

@Configuration(proxyBeanMethods = false)
class UserSqsListenerRegistrarConfiguration {
    @Bean
    fun userSqsListenerRegistrar(): ListenerAnnotationRegistrar =
        ListenerAnnotationRegistrar(mockk(relaxed = true), mockk(relaxed = true))
}
