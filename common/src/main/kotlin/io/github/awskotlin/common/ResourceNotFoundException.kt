package io.github.awskotlin.common

/** An AWS resource could not be resolved to an existing resource. */
open class ResourceNotFoundException(message: String, cause: Throwable? = null) : AwskotlinException(message, cause)
