package io.github.awskotlin.model

/** Converts message payloads to and from message bodies. */
interface MessageConverter {
    /** Serializes [payload] into a message body. */
    fun toBody(payload: Any): String

    /** Deserializes [body] into an instance of [targetType]. */
    fun <T : Any> fromBody(body: String, targetType: Class<T>): T
}
