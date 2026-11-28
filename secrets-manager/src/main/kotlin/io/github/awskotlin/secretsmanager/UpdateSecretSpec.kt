package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.model.UpdateSecretResponse
import aws.sdk.kotlin.services.secretsmanager.updateSecret

/**
 * Configuration receiver for [SecretOperations.update]. Options are set as properties inside
 * the update configuration lambda; the internal terminal [execute] sends the request and
 * propagates SDK exceptions unchanged.
 */
class UpdateSecretSpec internal constructor(
    private val client: SecretsManagerClient,
    private val secretId: String,
    private val secretValue: String,
) {
    /** The secret description. */
    var description: String? = null

    /** The KMS key used to encrypt the secret. */
    var kmsKeyId: String? = null

    internal suspend fun execute(): UpdateSecretResponse = client.updateSecret {
        secretId = this@UpdateSecretSpec.secretId
        secretString = secretValue
        // Qualified references: unqualified names would resolve to the request builder's own properties.
        this.description = this@UpdateSecretSpec.description
        this.kmsKeyId = this@UpdateSecretSpec.kmsKeyId
    }
}
