package io.github.awskotlin.secretsmanager.autoconfigure

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient

/**
 * Callback for customizing the auto-configured [SecretsManagerClient] beyond region,
 * credentials, and endpoint properties. Declare one or more beans; they run in
 * [org.springframework.core.annotation.Order] after the starter applies its defaults.
 */
fun interface SecretsManagerClientCustomizer {
    /** Mutates [builder] before the client is built. */
    fun customize(builder: SecretsManagerClient.Config.Builder)
}
