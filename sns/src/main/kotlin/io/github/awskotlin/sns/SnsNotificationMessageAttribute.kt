package io.github.awskotlin.sns

/**
 * An SNS notification envelope message attribute (`MessageAttributes` entry).
 *
 * SNS delivers attributes as `{ "Type": "...", "Value": "..." }` in the JSON envelope.
 */
data class SnsNotificationMessageAttribute(
    /** Attribute data type (for example `String`, `Number`, `Binary`). */
    val type: String,
    /** Attribute value as a string (SNS always serializes envelope values as strings). */
    val value: String
)
