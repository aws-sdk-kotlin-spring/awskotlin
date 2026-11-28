package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.deleteSecret
import aws.sdk.kotlin.services.secretsmanager.getSecretValue
import aws.sdk.kotlin.services.secretsmanager.model.CreateSecretResponse
import aws.sdk.kotlin.services.secretsmanager.model.DeleteSecretResponse
import aws.sdk.kotlin.services.secretsmanager.model.GetSecretValueResponse
import aws.sdk.kotlin.services.secretsmanager.model.UpdateSecretResponse

/**
 * Secret-scoped Secrets Manager operations. Created via [SecretsManagerTemplate.secret].
 *
 * Operations map directly to the matching SDK requests and propagate SDK exceptions
 * unchanged. [create] and [update] are direct suspend terminals that accept an optional
 * trailing configuration lambda for rich options.
 */
class SecretOperations internal constructor(private val client: SecretsManagerClient, private val secretId: String,) {
    /** Retrieves the secret value. */
    suspend fun get(): GetSecretValueResponse = client.getSecretValue {
        secretId = this@SecretOperations.secretId
    }

    /**
     * Creates a new secret named [secretId] with the given [secretValue]; options are set as
     * properties in the optional [configure] lambda ([CreateSecretSpec] receiver).
     */
    suspend fun create(secretValue: String, configure: CreateSecretSpec.() -> Unit = {}): CreateSecretResponse =
        CreateSecretSpec(client, secretId, secretValue).apply(configure).execute()

    /**
     * Updates the value of the existing secret [secretId] to [secretValue]; options are set as
     * properties in the optional [configure] lambda ([UpdateSecretSpec] receiver).
     */
    suspend fun update(secretValue: String, configure: UpdateSecretSpec.() -> Unit = {}): UpdateSecretResponse =
        UpdateSecretSpec(client, secretId, secretValue).apply(configure).execute()

    /**
     * Deletes the secret [secretId]. When [forceDeleteWithoutRecovery] is `true` the secret
     * is deleted immediately without a recovery window; otherwise the SDK default applies.
     */
    suspend fun delete(forceDeleteWithoutRecovery: Boolean = false): DeleteSecretResponse = client.deleteSecret {
        secretId = this@SecretOperations.secretId
        this.forceDeleteWithoutRecovery = forceDeleteWithoutRecovery
    }
}
