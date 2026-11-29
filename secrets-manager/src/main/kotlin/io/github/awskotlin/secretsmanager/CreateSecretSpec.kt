package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.createSecret
import io.github.awskotlin.common.OperationException

/**
 * Configuration receiver for [SecretOperations.create]. The commonly-used description is
 * a direct parameter on [SecretOperations.create]; the remaining options are set by
 * calling the option methods inside the create configuration lambda. The internal
 * terminal [execute] sends the request and propagates SDK exceptions unchanged.
 */
class CreateSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val secretValue: String,
    private val description: String?,
) {
    private var kmsKeyId: String? = null
    private var forceOverwriteReplicaSecret: Boolean? = null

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
     * @throws OperationException if the create response carries no ARN or name.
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
            arn = response.arn ?: throw OperationException("CreateSecret returned no ARN for $secretId"),
            name = response.name ?: throw OperationException("CreateSecret returned no name for $secretId"),
            versionId = response.versionId,
        )
    }
}
