package io.github.awskotlin.secretsmanager

import java.time.Instant

/** Result of deleting a secret via [SecretOperations.delete]. */
data class DeleteSecretResult(
    /** The ARN of the deleted secret. */
    val arn: String?,
    /** The name of the deleted secret. */
    val name: String?,
    /** When the secret is scheduled for deletion, or `null` when [DeleteSecretSpec.forceDeleteWithoutRecovery] was used. */
    val deletionDate: Instant?,
)
