package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.createSecret

/**
 * Configuration receiver for [SecretOperations.create]. Options are set by calling the
 * option methods inside the create configuration lambda; the internal terminal
 * [execute] sends the request and propagates SDK exceptions unchanged.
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
    fun description(description: String) {
        this.description = description
    }

    /** Sets the KMS key used to encrypt the secret. */
    fun kmsKeyId(kmsKeyId: String) {
        this.kmsKeyId = kmsKeyId
    }

    /** Allows overwriting an existing replica secret; when unset the SDK default (false) applies. */
    fun forceOverwriteReplicaSecret(force: Boolean) {
        forceOverwriteReplicaSecret = force
    }

    /**
     * Creates the secret with the configured options.
     *
     * @throws IllegalStateException if the create response carries no ARN or name.
     */
    internal suspend fun execute(): CreateSecretResult {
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
