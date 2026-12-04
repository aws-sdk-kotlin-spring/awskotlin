package io.github.awskotlin.sns

/**
 * Error raised by SNS template operations.
 *
 * [code] identifies the failure for programmatic handling; [message] and [cause] are for
 * diagnostics.
 */
class SnsClientException(val code: Code, message: String, cause: Throwable? = null) :
    RuntimeException(message, cause) {
    /** Stable failure codes for [SnsClientException]. */
    enum class Code {
        /** Topic name or ARN could not be resolved. */
        NOT_FOUND,

        /** SNS notification envelope could not be parsed. */
        PARSE,

        /** SNS notification message body could not be decoded to the requested type. */
        CONVERSION,

        /** SDK response omitted a required field. */
        RESPONSE,

        /** Wrapped SDK or related operation failure. */
        OPERATION
    }
}
