package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient

/**
 * Secret-scoped Secrets Manager operations. Created via [SecretsManagerTemplate.secret].
 *
 * [get], [create], [update] and [delete] return accumulating specs whose options are
 * chained methods; their terminals ([GetSecretSpec.string]/[GetSecretSpec.bytes] or
 * `send()`) perform the request. SDK exceptions propagate unchanged.
 */
class SecretOperations internal constructor(private val client: SecretsManagerClient, private val secretId: String,) {
    /**
     * Returns accumulating options for retrieving the secret value. No request is made until
     * [GetSecretSpec.string] or [GetSecretSpec.bytes].
     */
    fun get(): GetSecretSpec = GetSecretSpec(client, secretId)

    /**
     * Returns accumulating options for creating a new secret named [secretId] with the given
     * [secretValue]. No request is made until [CreateSecretSpec.send].
     */
    fun create(secretValue: String): CreateSecretSpec = CreateSecretSpec(client, secretId, secretValue)

    /**
     * Returns accumulating options for updating the value of the existing secret [secretId] to
     * [secretValue]. No request is made until [UpdateSecretSpec.send].
     */
    fun update(secretValue: String): UpdateSecretSpec = UpdateSecretSpec(client, secretId, secretValue)

    /** Returns accumulating options for deleting the secret [secretId]. No request is made until [DeleteSecretSpec.send]. */
    fun delete(): DeleteSecretSpec = DeleteSecretSpec(client, secretId)
}
