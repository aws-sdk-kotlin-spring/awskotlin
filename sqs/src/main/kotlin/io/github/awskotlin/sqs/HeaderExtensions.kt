package io.github.awskotlin.sqs

import aws.sdk.kotlin.services.sqs.model.MessageAttributeValue
import io.github.awskotlin.model.Header

/** Maps this header onto an SQS [MessageAttributeValue]. */
fun Header.toSqsAttribute(): MessageAttributeValue = MessageAttributeValue {
    dataType = this@toSqsAttribute.dataType
    stringValue = this@toSqsAttribute.stringValue
    binaryValue = this@toSqsAttribute.binaryValue
}

/** Maps an SQS [MessageAttributeValue] onto a [Header]. */
fun MessageAttributeValue.toHeader(): Header = Header(
    dataType = dataType,
    stringValue = stringValue,
    binaryValue = binaryValue
)

/** Maps user headers onto the SQS message-attribute map. */
fun Map<String, Header>.toSqsAttributes(): Map<String, MessageAttributeValue> =
    mapValues { (_, header) -> header.toSqsAttribute() }

/** Maps an SQS message-attribute map onto user headers. */
fun Map<String, MessageAttributeValue>.toHeaders(): Map<String, Header> = mapValues { (_, value) -> value.toHeader() }
