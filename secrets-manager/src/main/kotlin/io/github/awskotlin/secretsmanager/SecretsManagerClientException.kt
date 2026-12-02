package io.github.awskotlin.secretsmanager

/**
 * Error raised by Secrets Manager template operations.
 *
 * [code] identifies the failure for programmatic handling; [message] and [cause] are for
 * diagnostics.
 */
class SecretsManagerClientException(
    val code: Code,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause) {
    /** Stable failure codes for [SecretsManagerClientException]. */
    enum class Code {
        /** SDK response omitted a required field. */
        RESPONSE,

        /** Wrapped SDK or related operation failure. */
        OPERATION,
    }
}
