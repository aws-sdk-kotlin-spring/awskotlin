package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.createSecret
import aws.sdk.kotlin.services.secretsmanager.model.CreateSecretResponse

/**
 * Configuration receiver for [SecretOperations.create]. Options are set as properties inside
 * the create configuration lambda; the internal terminal [execute] sends the request and
 * propagates SDK exceptions unchanged.
 */
class CreateSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val secretValue: String,
) {
    /** The secret description. */
    var description: String? = null

    /** The KMS key used to encrypt the secret. */
    var kmsKeyId: String? = null

    /** Allows overwriting an existing replica secret; when unset the SDK default (false) applies. */
    var forceOverwriteReplicaSecret: Boolean? = null

    internal suspend fun execute(): CreateSecretResponse = client.createSecret {
        name = this@CreateSecretSpec.secretId
        secretString = secretValue
        // Qualified references: unqualified names would resolve to the request builder's own properties.
        this.description = this@CreateSecretSpec.description
        this.kmsKeyId = this@CreateSecretSpec.kmsKeyId
        this.forceOverwriteReplicaSecret = this@CreateSecretSpec.forceOverwriteReplicaSecret
    }
}
