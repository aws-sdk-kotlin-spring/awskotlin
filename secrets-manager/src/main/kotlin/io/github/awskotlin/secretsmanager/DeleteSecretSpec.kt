package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.deleteSecret
import aws.smithy.kotlin.runtime.time.toJvmInstant

/**
 * Configuration receiver for [SecretOperations.delete]. Options are set by calling the
 * option methods inside the delete configuration lambda; the internal terminal
 * [execute] sends the request and propagates SDK exceptions unchanged.
 */
class DeleteSecretSpec internal constructor(private val client: SecretsManagerClient, private val secretId: String,) {
    private var forceDeleteWithoutRecovery: Boolean = false
    private var recoveryWindowInDays: Int? = null

    /**
     * Deletes the secret immediately without a recovery window. Mutually exclusive with
     * [recoveryWindowInDays].
     */
    fun forceDeleteWithoutRecovery(force: Boolean = true) {
        forceDeleteWithoutRecovery = force
    }

    /**
     * Sets the recovery window (in days) during which the secret can be restored.
     * Mutually exclusive with [forceDeleteWithoutRecovery].
     */
    fun recoveryWindowInDays(days: Int) {
        recoveryWindowInDays = days
    }

    /** Deletes the secret with the configured options. */
    internal suspend fun execute(): DeleteSecretResult {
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
