package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient

/**
 * Secret-scoped Secrets Manager operations. Created via [SecretsManagerTemplate.secret].
 *
 * [get] returns a spec for reading; its terminals [GetSecretSpec.string] and
 * [GetSecretSpec.bytes] perform the request. [create], [update] and [delete] are direct
 * suspend terminals that accept an optional trailing configuration lambda for rich
 * options. SDK exceptions propagate unchanged.
 */
class SecretOperations internal constructor(private val client: SecretsManagerClient, private val secretId: String,) {
    /**
     * Returns accumulating options for retrieving the secret value. No request is made until
     * [GetSecretSpec.string] or [GetSecretSpec.bytes].
     */
    fun get(): GetSecretSpec = GetSecretSpec(client, secretId)

    /**
     * Creates a new secret named [secretId] with the given [secretValue]; options are set by
     * calling the option methods in the optional trailing [configure] lambda
     * ([CreateSecretSpec] receiver). A direct suspend terminal that returns the create result.
     */
    suspend fun create(secretValue: String, configure: CreateSecretSpec.() -> Unit = {},): CreateSecretResult =
        CreateSecretSpec(client, secretId, secretValue).apply(configure).execute()

    /**
     * Updates the value of the existing secret [secretId] to [secretValue]; options are set
     * by calling the option methods in the optional trailing [configure] lambda
     * ([UpdateSecretSpec] receiver). A direct suspend terminal that returns the update result.
     */
    suspend fun update(secretValue: String, configure: UpdateSecretSpec.() -> Unit = {},): UpdateSecretResult =
        UpdateSecretSpec(client, secretId, secretValue).apply(configure).execute()

    /**
     * Deletes the secret [secretId]; options are set by calling the option methods in the
     * optional trailing [configure] lambda ([DeleteSecretSpec] receiver). A direct suspend
     * terminal that returns the delete result.
     */
    suspend fun delete(configure: DeleteSecretSpec.() -> Unit = {}): DeleteSecretResult =
        DeleteSecretSpec(client, secretId).apply(configure).execute()
}
