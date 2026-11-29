package io.github.awskotlin.secretsmanager

/** Result of creating a secret via [SecretOperations.create]. */
data class CreateSecretResult(
    /** The ARN of the created secret. */
    val arn: String,
    /** The name of the created secret. */
    val name: String,
    /** The version id of the created secret version. */
    val versionId: String?,
)
