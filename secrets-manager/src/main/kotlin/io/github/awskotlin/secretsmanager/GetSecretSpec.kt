package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.getSecretValue

/**
 * Accumulating options for a secret retrieval created by [SecretOperations.get]. Options
 * are chained methods; the terminals [string] and [bytes] perform the request. SDK
 * exceptions propagate unchanged.
 */
class GetSecretSpec internal constructor(private val client: SecretsManagerClient, private val secretId: String,) {
    private var versionId: String? = null
    private var versionStage: String? = null

    /** Requests a specific version of the secret. */
    fun versionId(versionId: String): GetSecretSpec = apply { this.versionId = versionId }

    /** Requests the version of the secret assigned to the given staging label. */
    fun versionStage(versionStage: String): GetSecretSpec = apply { this.versionStage = versionStage }

    /** Retrieves the secret as a string; `null` for binary secrets or an absent value. */
    suspend fun string(): String? {
        val response = fetch()
        return response.secretString
    }

    /** Retrieves the secret as raw bytes; `null` for string secrets or an absent value. */
    suspend fun bytes(): ByteArray? {
        val response = fetch()
        return response.secretBinary
    }

    private suspend fun fetch() = client.getSecretValue {
        secretId = this@GetSecretSpec.secretId
        this.versionId = this@GetSecretSpec.versionId
        this.versionStage = this@GetSecretSpec.versionStage
    }
}
