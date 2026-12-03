package io.github.awskotlin.sns

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Parses the SNS JSON notification envelope delivered to subscribers.
 *
 * Typical use is SNS -> SQS fan-out: subscribe a queue with
 * `subscribe("sqs", queueArn, rawMessageDelivery = false)`. With both starters on the
 * classpath, `@SqsListener` methods can take [SnsNotification] directly (via
 * [SnsNotificationSqsMessageConverter]); otherwise receive the body as a String and call
 * [parse].
 *
 * Unknown envelope fields are ignored. A missing or unknown `Type`, or a missing required
 * `MessageId`, `TopicArn` or `Message` field, raises [SnsClientException] with
 * [SnsClientException.Code.PARSE].
 */
object SnsNotificationParser {
    /**
     * Parses [body] as an SNS JSON notification envelope.
     *
     * @throws SnsClientException with [SnsClientException.Code.PARSE] if the body is not
     * valid JSON, is not a JSON object, has a missing/unknown `Type`, or lacks a required
     * string field.
     */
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
            SnsNotificationType.entries.firstOrNull { it.name == rawType }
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

    private fun parseMessageAttributes(root: JsonObject): Map<String, SnsNotificationMessageAttribute> {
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
            SnsNotificationMessageAttribute(type = type, value = attrValue)
        }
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
