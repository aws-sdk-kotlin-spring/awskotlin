package io.github.awskotlin.sns

import io.github.awskotlin.sqs.SqsClientException
import io.github.awskotlin.sqs.SqsMessageConverter

/**
 * [SqsMessageConverter] decorator that deserializes SQS bodies as [SnsNotification]
 * envelopes when the receive / `@SqsListener` target type is [SnsNotification].
 *
 * All other conversions (and all [toBody] calls) are delegated. Parse failures from
 * [SnsNotificationParser] are rethrown as [SqsClientException] with
 * [SqsClientException.Code.CONVERSION] so SQS conversion error policies apply.
 */
class SnsNotificationSqsMessageConverter(private val delegate: SqsMessageConverter) : SqsMessageConverter {
    override fun toBody(payload: Any): String = delegate.toBody(payload)

    override fun <T : Any> fromBody(body: String, targetType: Class<T>): T {
        if (targetType != SnsNotification::class.java) {
            return delegate.fromBody(body, targetType)
        }
        return try {
            @Suppress("UNCHECKED_CAST")
            SnsNotificationParser.parse(body) as T
        } catch (e: SnsClientException) {
            throw SqsClientException(
                SqsClientException.Code.CONVERSION,
                "Failed to deserialize message body to ${targetType.name}",
                e
            )
        }
    }
}
