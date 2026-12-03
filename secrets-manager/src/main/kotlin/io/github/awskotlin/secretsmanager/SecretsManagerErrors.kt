package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.model.ResourceNotFoundException
import aws.sdk.kotlin.services.secretsmanager.model.SecretsManagerException as SdkSecretsManagerException

/**
 * Runs [block] and maps [ResourceNotFoundException] to
 * [SecretsManagerClientException.Code.NOT_FOUND] and other [SdkSecretsManagerException]s
 * to [SecretsManagerClientException.Code.OPERATION], preserving [cause].
 */
internal suspend inline fun <T> mapSecretsManagerErrors(
    notFoundMessage: String,
    operationMessage: String,
    block: suspend () -> T
): T = try {
    block()
} catch (e: ResourceNotFoundException) {
    throw SecretsManagerClientException(SecretsManagerClientException.Code.NOT_FOUND, notFoundMessage, e)
} catch (e: SdkSecretsManagerException) {
    throw SecretsManagerClientException(SecretsManagerClientException.Code.OPERATION, operationMessage, e)
}
