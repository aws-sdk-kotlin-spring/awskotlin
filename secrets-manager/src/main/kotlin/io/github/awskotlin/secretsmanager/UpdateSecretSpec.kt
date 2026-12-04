package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.model.ResourceNotFoundException
import aws.sdk.kotlin.services.secretsmanager.updateSecret
import aws.sdk.kotlin.services.secretsmanager.model.SecretsManagerException as SdkSecretsManagerException

/**
 * Configuration receiver for [SecretOperations.update]. The commonly-used description is
 * a direct parameter on [SecretOperations.update]; the remaining options are set by
 * calling the option methods inside the update configuration lambda. The internal
 * terminal [execute] maps modeled SDK errors to [SecretsManagerClientException].
 */
class UpdateSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val secretValue: String,
    private val description: String?
) {
    private var kmsKeyId: String? = null

    /** Sets the KMS key used to encrypt the secret. */
    fun kmsKeyId(kmsKeyId: String) {
        this.kmsKeyId = kmsKeyId
    }

    /**
     * Updates the secret with the configured options.
     *
     * @throws SecretsManagerClientException if the update response carries no ARN or name,
     * or when the SDK reports a modeled failure.
     */
    internal suspend fun execute(): UpdateSecretResult {
        val response = try {
            client.updateSecret {
                secretId = this@UpdateSecretSpec.secretId
                secretString = secretValue
                // Qualified references: unqualified names would resolve to the request builder's own properties.
                this.description = this@UpdateSecretSpec.description
                this.kmsKeyId = this@UpdateSecretSpec.kmsKeyId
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
                "Failed to update secret $secretId",
                e
            )
        }
        return UpdateSecretResult(
            arn = response.arn ?: throw SecretsManagerClientException(
                SecretsManagerClientException.Code.RESPONSE,
                "UpdateSecret returned no ARN for $secretId"
            ),
            name = response.name ?: throw SecretsManagerClientException(
                SecretsManagerClientException.Code.RESPONSE,
                "UpdateSecret returned no name for $secretId"
            ),
            versionId = response.versionId
        )
    }
}
