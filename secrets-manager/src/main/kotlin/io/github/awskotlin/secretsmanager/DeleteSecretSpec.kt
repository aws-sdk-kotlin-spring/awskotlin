package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.deleteSecret
import aws.smithy.kotlin.runtime.time.toJvmInstant

/**
 * Configuration receiver for [SecretOperations.delete]. The commonly-used
 * forceDeleteWithoutRecovery option is a direct parameter on [SecretOperations.delete];
 * the remaining options are set by calling the option methods inside the delete
 * configuration lambda. The internal terminal [execute] maps modeled SDK errors to
 * [SecretsManagerClientException].
 */
class DeleteSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val forceDeleteWithoutRecovery: Boolean
) {
    private var recoveryWindowInDays: Int? = null

    /**
     * Sets the recovery window (in days) during which the secret can be restored.
     * Mutually exclusive with [SecretOperations.delete]'s `forceDeleteWithoutRecovery`.
     */
    fun recoveryWindowInDays(days: Int) {
        recoveryWindowInDays = days
    }

    /** Deletes the secret with the configured options. */
    internal suspend fun execute(): DeleteSecretResult = mapSecretsManagerErrors(
        notFoundMessage = "Secret not found: $secretId",
        operationMessage = "Failed to delete secret $secretId"
    ) {
        val response = client.deleteSecret {
            secretId = this@DeleteSecretSpec.secretId
            this.forceDeleteWithoutRecovery = this@DeleteSecretSpec.forceDeleteWithoutRecovery
            this.recoveryWindowInDays = this@DeleteSecretSpec.recoveryWindowInDays?.toLong()
        }
        DeleteSecretResult(
            arn = response.arn,
            name = response.name,
            deletionDate = response.deletionDate?.toJvmInstant()
        )
    }
}
