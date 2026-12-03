package io.github.awskotlin.sqs

import tools.jackson.core.JacksonException
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule

/**
 * Jackson 3 based converter.
 *
 * String payloads pass through unchanged in both directions; all other payloads are
 * serialized/deserialized as JSON. The no-arg constructor builds a default [JsonMapper]
 * with the Kotlin module and unknown properties ignored; prefer
 * [JacksonSqsMessageConverter] `(mapper)` in Spring so `spring.jackson.*` customizations
 * apply. Conversion failures are wrapped in [SqsClientException] with
 * [SqsClientException.Code.CONVERSION] and the Jackson error preserved as the cause.
 */
class JacksonSqsMessageConverter(
    private val mapper: JsonMapper = defaultMapper(),
) : SqsMessageConverter {
    override fun toBody(payload: Any): String {
        if (payload is String) return payload
        return try {
            mapper.writeValueAsString(payload)
        } catch (e: JacksonException) {
            throw SqsClientException(
                SqsClientException.Code.CONVERSION,
                "Failed to serialize payload of type ${payload.javaClass.name} to a message body",
                e,
            )
        }
    }

    override fun <T : Any> fromBody(body: String, targetType: Class<T>): T {
        if (targetType == String::class.java) {
            @Suppress("UNCHECKED_CAST")
            return body as T
        }
        return try {
            mapper.readValue(body, targetType)
                ?: throw SqsClientException(
                    SqsClientException.Code.CONVERSION,
                    "Message body converted to null for type ${targetType.name}",
                )
        } catch (e: SqsClientException) {
            throw e
        } catch (e: JacksonException) {
            throw SqsClientException(
                SqsClientException.Code.CONVERSION,
                "Failed to deserialize message body to ${targetType.name}",
                e,
            )
        }
    }

    companion object {
        fun defaultMapper(): JsonMapper =
            JsonMapper.builder()
                .addModule(kotlinModule())
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build()
    }
}
