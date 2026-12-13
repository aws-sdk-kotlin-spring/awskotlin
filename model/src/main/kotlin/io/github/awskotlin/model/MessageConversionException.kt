package io.github.awskotlin.model

/**
 * A payload could not be serialized or deserialized.
 *
 * Service templates map this to their own conversion error. [cause] is the serializer
 * or parser failure.
 */
class MessageConversionException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
