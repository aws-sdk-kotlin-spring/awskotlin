package io.github.awskotlin.secretsmanager

/**
 * Error raised by Secrets Manager template operations.
 *
 * [code] identifies the failure for programmatic handling; [message] and [cause] are for
 * diagnostics. Modeled SDK errors are mapped here with the original cause preserved:
 * `ResourceNotFoundException` becomes [Code.NOT_FOUND]; other `SecretsManagerException`s
 * become [Code.OPERATION]. Missing required response fields become [Code.RESPONSE].
 */
class SecretsManagerClientException(val code: Code, message: String, cause: Throwable? = null) :
    RuntimeException(message, cause) {
    /** Stable failure codes for [SecretsManagerClientException]. */
    enum class Code {
        /** Secret id could not be resolved. */
        NOT_FOUND,

        /** SDK response omitted a required field. */
        RESPONSE,

        /** Wrapped SDK or related operation failure. */
        OPERATION
    }
}
