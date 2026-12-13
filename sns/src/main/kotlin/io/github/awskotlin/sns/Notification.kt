package io.github.awskotlin.sns

import io.github.awskotlin.model.Header
import io.github.awskotlin.model.MessageConversionException
import io.github.awskotlin.model.MessageConverter
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

/**
 * An SNS JSON notification envelope as delivered to subscribers (for example an SQS queue
 * subscribed to a topic without raw message delivery).
 *
 * Field names follow the SNS envelope keys: `Type`, `MessageId`, `TopicArn`, `Message`,
 * `Subject`, `Timestamp`, `SignatureVersion`, `Signature`, `SigningCertURL`,
 * `UnsubscribeURL`, `Token`, `SequenceNumber` and `MessageAttributes`.
 * Obtain instances via [NotificationMessageConverter] when receiving from SQS
 * (for example an `@SqsListener` parameter of type [Notification]).
 *
 * Decode a JSON [message] body with [decodeMessage] when the published payload is structured.
 *
 * @property type the envelope `Type`.
 * @property messageId unique identifier of the notification.
 * @property topicArn ARN of the topic the message was published to.
 * @property message the message body as published (still a String; use [decodeMessage] for JSON).
 * @property subject optional subject supplied at publish time.
 * @property timestamp ISO-8601 publish time, kept as the raw string.
 * @property signatureVersion version of the signature algorithm.
 * @property signature base64-encoded signature of the envelope.
 * @property signingCertUrl URL of the certificate used to sign the envelope.
 * @property unsubscribeUrl URL for unsubscribing the endpoint.
 * @property token confirmation token present on subscription/unsubscribe confirmation messages.
 * @property sequenceNumber FIFO sequence number when present on the envelope.
 * @property messageAttributes SNS message attributes from the envelope (empty when absent),
 * mapped to [Header] with [Header.stringValue] holding the envelope `Value`.
 */
data class Notification(
    val type: NotificationType,
    val messageId: String,
    val topicArn: String,
    val message: String,
    val subject: String? = null,
    val timestamp: String? = null,
    val signatureVersion: String? = null,
    val signature: String? = null,
    val signingCertUrl: String? = null,
    val unsubscribeUrl: String? = null,
    val token: String? = null,
    val sequenceNumber: String? = null,
    val messageAttributes: Map<String, Header> = emptyMap()
) {
    /**
     * Deserializes [message] as JSON of type [T] using [converter].
     *
     * @throws SnsClientException with [SnsClientException.Code.CONVERSION] when decoding fails.
     */
    inline fun <reified T : Any> decodeMessage(converter: MessageConverter): T = try {
        converter.fromBody(message, T::class.java)
    } catch (e: MessageConversionException) {
        throw SnsClientException(
            SnsClientException.Code.CONVERSION,
            e.message ?: "Failed to decode SNS notification message as ${T::class.java.name}",
            e
        )
    }

    /**
     * Deserializes [message] as JSON of type [T] using [json].
     *
     * Prefer [decodeMessage] with a [MessageConverter] when the application already has one.
     *
     * @throws SnsClientException with [SnsClientException.Code.CONVERSION] when decoding fails.
     */
    inline fun <reified T> decodeMessage(json: Json = DefaultJson): T =
        decodeMessage(json.serializersModule.serializer(), json)

    /**
     * Deserializes [message] as JSON using [deserializer] and [json].
     *
     * @throws SnsClientException with [SnsClientException.Code.CONVERSION] when decoding fails.
     */
    fun <T> decodeMessage(deserializer: DeserializationStrategy<T>, json: Json = DefaultJson): T = try {
        json.decodeFromString(deserializer, message)
    } catch (e: Exception) {
        throw SnsClientException(
            SnsClientException.Code.CONVERSION,
            "Failed to decode SNS notification message as ${deserializer.descriptor.serialName}",
            e
        )
    }

    companion object {
        /** Shared kotlinx Json used by [decodeMessage] when callers do not supply one. */
        val DefaultJson: Json = Json { ignoreUnknownKeys = true }
    }
}
