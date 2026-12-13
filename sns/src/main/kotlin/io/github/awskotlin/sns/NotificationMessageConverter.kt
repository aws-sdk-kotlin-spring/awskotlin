package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import io.github.awskotlin.sqs.MessageConverter
import io.github.awskotlin.sqs.SqsClientException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Base64

/**
 * [MessageConverter] decorator that deserializes SQS bodies as [SnsNotification]
 * envelopes when the receive / `@SqsListener` target type is [SnsNotification].
 *
 * All other conversions (and all [toBody] calls) are delegated. Envelope parse failures are
 * rethrown as [SqsClientException] with [SqsClientException.Code.CONVERSION] (cause is
 * [SnsClientException] with [SnsClientException.Code.PARSE]) so SQS conversion error policies
 * apply.
 *
 * Unknown envelope fields are ignored. A missing or unknown `Type`, or a missing required
 * `MessageId`, `TopicArn` or `Message` field, raises a parse failure as above.
 */
class NotificationMessageConverter(private val delegate: MessageConverter) : MessageConverter {
    private val envelopeParser = EnvelopeParser()

    override fun toBody(payload: Any): String = delegate.toBody(payload)

    override fun <T : Any> fromBody(body: String, targetType: Class<T>): T {
        if (targetType != SnsNotification::class.java) {
            return delegate.fromBody(body, targetType)
        }
        return try {
            @Suppress("UNCHECKED_CAST")
            envelopeParser.parse(body) as T
        } catch (e: SnsClientException) {
            throw SqsClientException(
                SqsClientException.Code.CONVERSION,
                "Failed to deserialize message body to ${targetType.name}",
                e
            )
        }
    }

    /** Parses the SNS JSON notification envelope delivered in an SQS message body. */
    private inner class EnvelopeParser {
        fun parse(body: String): SnsNotification {
            val root =
                try {
                    Json.parseToJsonElement(body)
                } catch (e: SerializationException) {
                    throw SnsClientException(
                        SnsClientException.Code.PARSE,
                        "SNS notification envelope is not valid JSON",
                        e
                    )
                }
            if (root !is JsonObject) {
                throw SnsClientException(
                    SnsClientException.Code.PARSE,
                    "SNS notification envelope must be a JSON object"
                )
            }
            val rawType = requiredText(root, "Type")
            val type =
                NotificationType.entries.firstOrNull { it.name == rawType }
                    ?: throw SnsClientException(
                        SnsClientException.Code.PARSE,
                        "Unknown SNS notification Type '$rawType'"
                    )
            return SnsNotification(
                type = type,
                messageId = requiredText(root, "MessageId"),
                topicArn = requiredText(root, "TopicArn"),
                message = requiredText(root, "Message"),
                subject = optionalText(root, "Subject"),
                timestamp = optionalText(root, "Timestamp"),
                signatureVersion = optionalText(root, "SignatureVersion"),
                signature = optionalText(root, "Signature"),
                signingCertUrl = optionalText(root, "SigningCertURL"),
                unsubscribeUrl = optionalText(root, "UnsubscribeURL"),
                token = optionalText(root, "Token"),
                sequenceNumber = optionalText(root, "SequenceNumber"),
                messageAttributes = parseMessageAttributes(root)
            )
        }

        private fun parseMessageAttributes(root: JsonObject): Map<String, MessageAttributeValue> {
            val element = root["MessageAttributes"] ?: return emptyMap()
            if (element !is JsonObject) {
                throw SnsClientException(
                    SnsClientException.Code.PARSE,
                    "SNS notification MessageAttributes must be a JSON object"
                )
            }
            return element.mapValues { (name, value) ->
                val attr =
                    try {
                        value.jsonObject
                    } catch (e: IllegalArgumentException) {
                        throw SnsClientException(
                            SnsClientException.Code.PARSE,
                            "SNS notification MessageAttributes['$name'] must be a JSON object",
                            e
                        )
                    }
                val type =
                    attr["Type"]?.jsonPrimitive?.contentOrNull
                        ?: throw SnsClientException(
                            SnsClientException.Code.PARSE,
                            "SNS notification MessageAttributes['$name'] is missing string field 'Type'"
                        )
                val attrValue =
                    attr["Value"]?.jsonPrimitive?.contentOrNull
                        ?: throw SnsClientException(
                            SnsClientException.Code.PARSE,
                            "SNS notification MessageAttributes['$name'] is missing string field 'Value'"
                        )
                toMessageAttribute(name, type, attrValue)
            }
        }

        private fun toMessageAttribute(name: String, type: String, value: String): MessageAttributeValue {
            val binary = type == "Binary" || type.startsWith("Binary.")
            return MessageAttributeValue {
                dataType = type
                if (binary) {
                    binaryValue = decodeBinaryAttribute(name, value)
                } else {
                    stringValue = value
                }
            }
        }

        private fun decodeBinaryAttribute(name: String, value: String): ByteArray = try {
            Base64.getDecoder().decode(value)
        } catch (e: IllegalArgumentException) {
            throw SnsClientException(
                SnsClientException.Code.PARSE,
                "SNS notification MessageAttributes['$name'] has a Binary Value that is not valid Base64",
                e
            )
        }

        private fun requiredText(root: JsonObject, field: String): String {
            val element = root[field]
            if (element !is JsonPrimitive || !element.isString) {
                throw SnsClientException(
                    SnsClientException.Code.PARSE,
                    "SNS notification envelope is missing required string field '$field'"
                )
            }
            return element.content
        }

        private fun optionalText(root: JsonObject, field: String): String? =
            (root[field] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}
