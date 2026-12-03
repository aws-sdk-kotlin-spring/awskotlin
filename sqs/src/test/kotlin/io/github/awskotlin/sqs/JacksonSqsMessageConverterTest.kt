package io.github.awskotlin.sqs

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import tools.jackson.core.JacksonException

data class JacksonOrder(val id: String, val quantity: Int)

class JacksonSqsMessageConverterTest {
    private val converter = JacksonSqsMessageConverter()

    @Test
    fun `toBody returns String payload unchanged`() {
        converter.toBody("plain text, not JSON") shouldBe "plain text, not JSON"
    }

    @Test
    fun `fromBody returns body unchanged for String target`() {
        converter.fromBody("plain text, not JSON", String::class.java) shouldBe "plain text, not JSON"
    }

    @Test
    fun `data class roundtrips through JSON`() {
        val order = JacksonOrder("o-1", 2)
        val body = converter.toBody(order)
        body shouldBe """{"id":"o-1","quantity":2}"""
        converter.fromBody(body, JacksonOrder::class.java) shouldBe order
    }

    @Test
    fun `unknown JSON fields are ignored`() {
        val body = """{"id":"o-2","quantity":1,"extra":"ignored"}"""
        converter.fromBody(body, JacksonOrder::class.java) shouldBe JacksonOrder("o-2", 1)
    }

    @Test
    fun `serialization failure throws SqsClientException CONVERSION`() {
        val cyclic = mutableListOf<Any>()
        cyclic.add(cyclic)
        val thrown = shouldThrow<SqsClientException> { converter.toBody(cyclic) }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        thrown.cause.shouldBeInstanceOf<JacksonException>()
    }

    @Test
    fun `deserialization failure throws SqsClientException CONVERSION`() {
        val thrown = shouldThrow<SqsClientException> {
            converter.fromBody("{not json", JacksonOrder::class.java)
        }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
        thrown.cause.shouldBeInstanceOf<JacksonException>()
    }

    @Test
    fun `null JSON body throws SqsClientException CONVERSION`() {
        val thrown = shouldThrow<SqsClientException> {
            converter.fromBody("null", JacksonOrder::class.java)
        }
        thrown.code shouldBe SqsClientException.Code.CONVERSION
    }
}
