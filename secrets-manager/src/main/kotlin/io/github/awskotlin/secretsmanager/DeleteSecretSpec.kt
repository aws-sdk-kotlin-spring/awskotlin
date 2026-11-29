package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.deleteSecret
import aws.smithy.kotlin.runtime.time.toJvmInstant

/**
 * Accumulating options for a secret deletion created by [SecretOperations.delete]. Options
 * are chained methods; the suspend terminal [send] deletes the secret and maps the
 * response to a [DeleteSecretResult]. SDK exceptions propagate unchanged.
 */
class DeleteSecretSpec internal constructor(private val client: SecretsManagerClient, private val secretId: String,) {
    private var forceDeleteWithoutRecovery: Boolean = false
    private var recoveryWindowInDays: Int? = null

    /**
     * Deletes the secret immediately without a recovery window. Mutually exclusive with
     * [recoveryWindowInDays].
     */
    fun forceDeleteWithoutRecovery(force: Boolean = true): DeleteSecretSpec = apply {
        forceDeleteWithoutRecovery = force
    }

    /**
     * Sets the recovery window (in days) during which the secret can be restored.
     * Mutually exclusive with [forceDeleteWithoutRecovery].
     */
    fun recoveryWindowInDays(days: Int): DeleteSecretSpec = apply { recoveryWindowInDays = days }

    /** Deletes the secret with the configured options. */
    suspend fun send(): DeleteSecretResult {
        val response = client.deleteSecret {
            secretId = this@DeleteSecretSpec.secretId
            this.forceDeleteWithoutRecovery = this@DeleteSecretSpec.forceDeleteWithoutRecovery
            this.recoveryWindowInDays = this@DeleteSecretSpec.recoveryWindowInDays?.toLong()
        }
        return DeleteSecretResult(
            arn = response.arn,
            name = response.name,
            deletionDate = response.deletionDate?.toJvmInstant(),
        )
    }
}
