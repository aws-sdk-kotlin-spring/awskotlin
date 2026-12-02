package io.github.awskotlin.sqs

/** Controls how [ReceiveSpec] handles a message body that fails to convert to the target type. */
enum class ConversionErrorPolicy {
    /** Throws [SqsClientException] with [SqsClientException.Code.CONVERSION]; no message is deleted. */
    FAIL,

    /**
     * Drops the message from the results and leaves it in the queue — it becomes visible
     * again after the visibility timeout. The message is never deleted in this mode.
     */
    SKIP,
}
