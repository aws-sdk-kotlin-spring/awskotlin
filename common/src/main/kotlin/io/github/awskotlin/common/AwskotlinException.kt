package io.github.awskotlin.common

/**
 * Base error for all template operations across the awskotlin modules.
 *
 * Template-raised errors always extend this type, so one catch clause covers resource
 * resolution failures, validation errors and conversion failures. SDK exceptions
 * propagate unchanged except where a module documents otherwise.
 */
open class AwskotlinException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
