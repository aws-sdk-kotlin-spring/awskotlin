package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.deleteSecret
import aws.sdk.kotlin.services.secretsmanager.model.ResourceNotFoundException
import aws.smithy.kotlin.runtime.time.toJvmInstant
import aws.sdk.kotlin.services.secretsmanager.model.SecretsManagerException as SdkSecretsManagerException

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
    internal suspend fun execute(): DeleteSecretResult {
        val response = try {
            client.deleteSecret {
                secretId = this@DeleteSecretSpec.secretId
                this.forceDeleteWithoutRecovery = this@DeleteSecretSpec.forceDeleteWithoutRecovery
                this.recoveryWindowInDays = this@DeleteSecretSpec.recoveryWindowInDays?.toLong()
            }
        } catch (e: ResourceNotFoundException) {
            throw SecretsManagerClientException(
                SecretsManagerClientException.Code.NOT_FOUND,
                "Secret not found: $secretId",
                e
            )
        } catch (e: SdkSecretsManagerException) {
            throw SecretsManagerClientException(
                SecretsManagerClientException.Code.OPERATION,
                "Failed to delete secret $secretId",
                e
            )
        }
        return DeleteSecretResult(
            arn = response.arn,
            name = response.name,
            deletionDate = response.deletionDate?.toJvmInstant()
        )
    }
}
