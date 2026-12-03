package io.github.awskotlin.s3

/**
 * Error raised by S3 template operations.
 *
 * [code] identifies the failure for programmatic handling; [message] and [cause] are for
 * diagnostics. Modeled SDK errors are mapped here with the original cause preserved:
 * `NotFound`, `NoSuchKey` and `NoSuchBucket` become [Code.NOT_FOUND]; other
 * `S3Exception`s become [Code.OPERATION]. [BucketAdminOperations.exists] and
 * [ObjectOperations.exists] map not-found to `false` instead of throwing.
 */
class S3ClientException(val code: Code, message: String, cause: Throwable? = null) : RuntimeException(message, cause) {
    /** Stable failure codes for [S3ClientException]. */
    enum class Code {
        /** Invalid arguments before an SDK call. */
        VALIDATION,

        /** Object or bucket could not be resolved when treated as an error. */
        NOT_FOUND,

        /** SDK response omitted a required field. */
        RESPONSE,

        /** Wrapped SDK or related operation failure. */
        OPERATION
    }
}
