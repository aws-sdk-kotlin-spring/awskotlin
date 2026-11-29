package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.updateSecret

/**
 * Accumulating options for a secret update created by [SecretOperations.update]. Options
 * are chained methods; the suspend terminal [send] updates the secret and maps the
 * response to an [UpdateSecretResult]. SDK exceptions propagate unchanged.
 */
class UpdateSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val secretValue: String,
) {
    private var description: String? = null
    private var kmsKeyId: String? = null

    /** Sets the secret description. */
    fun description(description: String): UpdateSecretSpec = apply { this.description = description }

    /** Sets the KMS key used to encrypt the secret. */
    fun kmsKeyId(kmsKeyId: String): UpdateSecretSpec = apply { this.kmsKeyId = kmsKeyId }

    /**
     * Updates the secret with the configured options.
     *
     * @throws IllegalStateException if the update response carries no ARN or name.
     */
    suspend fun send(): UpdateSecretResult {
        val response = client.updateSecret {
            secretId = this@UpdateSecretSpec.secretId
            secretString = secretValue
            // Qualified references: unqualified names would resolve to the request builder's own properties.
            this.description = this@UpdateSecretSpec.description
            this.kmsKeyId = this@UpdateSecretSpec.kmsKeyId
        }
        return UpdateSecretResult(
            arn = response.arn ?: throw IllegalStateException("UpdateSecret returned no ARN for $secretId"),
            name = response.name ?: throw IllegalStateException("UpdateSecret returned no name for $secretId"),
            versionId = response.versionId,
        )
    }
}
