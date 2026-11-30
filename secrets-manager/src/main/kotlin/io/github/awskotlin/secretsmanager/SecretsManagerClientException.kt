package io.github.awskotlin.secretsmanager

/**
 * Base error for Secrets Manager template operations.
 *
 * Template-raised errors extend this type; the base itself is thrown for SDK
 * anomalies (a guaranteed field absent in the response). SDK exceptions otherwise
 * propagate unchanged.
 */
open class SecretsManagerClientException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
