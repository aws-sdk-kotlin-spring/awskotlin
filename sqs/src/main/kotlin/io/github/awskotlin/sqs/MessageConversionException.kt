package io.github.awskotlin.sqs

import io.github.awskotlin.common.AwskotlinException

/** A message payload could not be serialized or deserialized. */
class MessageConversionException(message: String, cause: Throwable? = null) : AwskotlinException(message, cause)
