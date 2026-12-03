package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.getSecretValue
import aws.sdk.kotlin.services.secretsmanager.model.ResourceNotFoundException
import aws.sdk.kotlin.services.secretsmanager.model.SecretsManagerException as SdkSecretsManagerException

/**
 * Secret-scoped Secrets Manager operations. Created via [SecretsManagerTemplate.secret].
 *
 * [string] and [bytes] are direct suspend terminals for reading; optional [versionId] and
 * [versionStage] cover less-common GetSecretValue options. [create], [update] and [delete]
 * are direct suspend terminals that accept an optional trailing configuration lambda for
 * rich options. Modeled SDK errors are mapped to [SecretsManagerClientException] with the
 * original cause preserved.
 */
class SecretOperations internal constructor(private val client: SecretsManagerClient, private val secretId: String) {
    /**
     * Retrieves the secret as a string; `null` for binary secrets or an absent value.
     * Optional [versionId] and [versionStage] select a specific version.
     */
    suspend fun string(versionId: String? = null, versionStage: String? = null): String? =
        fetch(versionId, versionStage).secretString

    /**
     * Retrieves the secret as raw bytes; `null` for string secrets or an absent value.
     * Optional [versionId] and [versionStage] select a specific version.
     */
    suspend fun bytes(versionId: String? = null, versionStage: String? = null): ByteArray? =
        fetch(versionId, versionStage).secretBinary

    /**
     * Creates a new secret named [secretId] with the given [secretValue]; the commonly-used
     * [description] is a direct parameter, and the remaining options are set by calling the
     * option methods in the optional trailing [configure] lambda ([CreateSecretSpec]
     * receiver). A direct suspend terminal that returns the create result.
     */
    suspend fun create(
        secretValue: String,
        description: String? = null,
        configure: CreateSecretSpec.() -> Unit = {}
    ): CreateSecretResult = CreateSecretSpec(client, secretId, secretValue, description).apply(configure).execute()

    /**
     * Updates the value of the existing secret [secretId] to [secretValue]; the commonly-used
     * [description] is a direct parameter, and the remaining options are set by calling the
     * option methods in the optional trailing [configure] lambda ([UpdateSecretSpec]
     * receiver). A direct suspend terminal that returns the update result.
     */
    suspend fun update(
        secretValue: String,
        description: String? = null,
        configure: UpdateSecretSpec.() -> Unit = {}
    ): UpdateSecretResult = UpdateSecretSpec(client, secretId, secretValue, description).apply(configure).execute()

    /**
     * Deletes the secret [secretId]; the commonly-used [forceDeleteWithoutRecovery] is a
     * direct parameter, and the remaining options are set by calling the option methods in
     * the optional trailing [configure] lambda ([DeleteSecretSpec] receiver). A direct
     * suspend terminal that returns the delete result.
     */
    suspend fun delete(
        forceDeleteWithoutRecovery: Boolean = false,
        configure: DeleteSecretSpec.() -> Unit = {}
    ): DeleteSecretResult = DeleteSecretSpec(client, secretId, forceDeleteWithoutRecovery).apply(configure).execute()

    private suspend fun fetch(versionId: String?, versionStage: String?) = try {
        client.getSecretValue {
            secretId = this@SecretOperations.secretId
            this.versionId = versionId
            this.versionStage = versionStage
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
            "Failed to get secret $secretId",
            e
        )
    }
}
