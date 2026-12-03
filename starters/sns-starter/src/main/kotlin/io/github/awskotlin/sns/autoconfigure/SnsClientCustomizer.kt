package io.github.awskotlin.sns.autoconfigure

import aws.sdk.kotlin.services.sns.SnsClient

/**
 * Callback for customizing the auto-configured [SnsClient] beyond region, credentials, and
 * endpoint properties. Declare one or more beans; they run in [org.springframework.core.annotation.Order]
 * after the starter applies its defaults.
 */
fun interface SnsClientCustomizer {
    /** Mutates [builder] before the client is built. */
    fun customize(builder: SnsClient.Config.Builder)
}
