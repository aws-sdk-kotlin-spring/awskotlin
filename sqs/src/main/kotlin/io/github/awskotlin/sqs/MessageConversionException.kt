package io.github.awskotlin.sqs

/** A message payload could not be serialized or deserialized. */
class MessageConversionException(message: String, cause: Throwable? = null) : SqsClientException(message, cause)
