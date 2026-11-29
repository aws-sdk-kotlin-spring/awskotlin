package io.github.awskotlin.secretsmanager

/** Result of updating a secret via [SecretOperations.update]. */
data class UpdateSecretResult(
    /** The ARN of the updated secret. */
    val arn: String,
    /** The name of the updated secret. */
    val name: String,
    /** The version id of the new secret version. */
    val versionId: String?,
)
