package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.createSecret

/**
 * Accumulating options for a secret creation created by [SecretOperations.create]. Options
 * are chained methods; the suspend terminal [send] creates the secret and maps the
 * response to a [CreateSecretResult]. SDK exceptions propagate unchanged.
 */
class CreateSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val secretValue: String,
) {
    private var description: String? = null
    private var kmsKeyId: String? = null
    private var forceOverwriteReplicaSecret: Boolean? = null

    /** Sets the secret description. */
    fun description(description: String): CreateSecretSpec = apply { this.description = description }

    /** Sets the KMS key used to encrypt the secret. */
    fun kmsKeyId(kmsKeyId: String): CreateSecretSpec = apply { this.kmsKeyId = kmsKeyId }

    /** Allows overwriting an existing replica secret; when unset the SDK default (false) applies. */
    fun forceOverwriteReplicaSecret(force: Boolean): CreateSecretSpec = apply { forceOverwriteReplicaSecret = force }

    /**
     * Creates the secret with the configured options.
     *
     * @throws IllegalStateException if the create response carries no ARN or name.
     */
    suspend fun send(): CreateSecretResult {
        val response = client.createSecret {
            name = this@CreateSecretSpec.secretId
            secretString = secretValue
            // Qualified references: unqualified names would resolve to the request builder's own properties.
            this.description = this@CreateSecretSpec.description
            this.kmsKeyId = this@CreateSecretSpec.kmsKeyId
            this.forceOverwriteReplicaSecret = this@CreateSecretSpec.forceOverwriteReplicaSecret
        }
        return CreateSecretResult(
            arn = response.arn ?: throw IllegalStateException("CreateSecret returned no ARN for $secretId"),
            name = response.name ?: throw IllegalStateException("CreateSecret returned no name for $secretId"),
            versionId = response.versionId,
        )
    }
}
