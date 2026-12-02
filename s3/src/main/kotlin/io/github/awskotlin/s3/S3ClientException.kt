package io.github.awskotlin.s3

/**
 * Error raised by S3 template operations.
 *
 * [code] identifies the failure for programmatic handling; [message] and [cause] are for
 * diagnostics. The S3 module currently raises no template errors — SDK exceptions propagate
 * unchanged and `exists()` checks map the modeled `NotFound` to `false` — but this type
 * gives one catch surface for any template-raised error the module adds later.
 */
class S3ClientException(
    val code: Code,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause) {
    /** Stable failure codes for [S3ClientException]. */
    enum class Code {
        /** Invalid arguments before an SDK call. */
        VALIDATION,

        /** Object or bucket could not be resolved when treated as an error. */
        NOT_FOUND,

        /** SDK response omitted a required field. */
        RESPONSE,

        /** Wrapped SDK or related operation failure. */
        OPERATION,
    }
}
