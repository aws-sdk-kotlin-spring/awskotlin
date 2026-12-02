package io.github.awskotlin.sqs

/**
 * Error raised by SQS template operations.
 *
 * [code] identifies the failure for programmatic handling; [message] and [cause] are for
 * diagnostics. Modeled SDK errors are mapped here with the original cause preserved.
 */
class SqsClientException(
    val code: Code,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause) {
    /** Stable failure codes for [SqsClientException]. */
    enum class Code {
        /** Invalid arguments before an SDK call. */
        VALIDATION,

        /** Queue name or URL could not be resolved. */
        NOT_FOUND,

        /** Message payload could not be serialized or deserialized. */
        CONVERSION,

        /** SDK response omitted a required field. */
        RESPONSE,

        /** Wrapped SDK or acknowledgement/operation failure. */
        OPERATION,
    }
}
