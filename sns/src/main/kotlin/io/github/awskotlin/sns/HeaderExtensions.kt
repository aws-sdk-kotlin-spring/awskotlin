package io.github.awskotlin.sns

import aws.sdk.kotlin.services.sns.model.MessageAttributeValue
import io.github.awskotlin.model.Header

/** Maps this header onto an SNS [MessageAttributeValue]. */
fun Header.toSnsAttribute(): MessageAttributeValue = MessageAttributeValue {
    dataType = this@toSnsAttribute.dataType
    stringValue = this@toSnsAttribute.stringValue
    binaryValue = this@toSnsAttribute.binaryValue
}

/** Maps an SNS [MessageAttributeValue] onto a [Header]. */
fun MessageAttributeValue.toHeader(): Header = Header(
    dataType = dataType,
    stringValue = stringValue,
    binaryValue = binaryValue
)

/** Maps user headers onto the SNS message-attribute map. */
fun Map<String, Header>.toSnsAttributes(): Map<String, MessageAttributeValue> =
    mapValues { (_, header) -> header.toSnsAttribute() }

/** Maps an SNS message-attribute map onto user headers. */
fun Map<String, MessageAttributeValue>.toHeaders(): Map<String, Header> = mapValues { (_, value) -> value.toHeader() }
