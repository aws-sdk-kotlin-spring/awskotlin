package io.github.awskotlin.common

/**
 * An operation failed validation, hit an SDK anomaly (a guaranteed field absent in the
 * response), or the SDK reported an error that a module maps to a typed template error.
 * The original cause is preserved.
 */
open class OperationException(message: String, cause: Throwable? = null) : AwskotlinException(message, cause)
