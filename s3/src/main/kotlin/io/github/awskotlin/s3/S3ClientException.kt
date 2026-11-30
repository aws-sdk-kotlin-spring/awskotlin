package io.github.awskotlin.s3

/**
 * Base error for S3 template operations.
 *
 * The S3 module currently raises no template errors — SDK exceptions propagate
 * unchanged and `exists()` checks map the modeled `NotFound` to `false` — but this
 * base gives one catch type for any template-raised error the module adds later.
 */
open class S3ClientException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
