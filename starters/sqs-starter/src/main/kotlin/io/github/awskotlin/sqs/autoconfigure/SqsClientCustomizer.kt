package io.github.awskotlin.sqs.autoconfigure

import aws.sdk.kotlin.services.sqs.SqsClient

/**
 * Callback for customizing the auto-configured [SqsClient] beyond region, credentials, and
 * endpoint properties. Declare one or more beans; they run in [org.springframework.core.annotation.Order]
 * after the starter applies its defaults.
 */
fun interface SqsClientCustomizer {
    /** Mutates [builder] before the client is built. */
    fun customize(builder: SqsClient.Config.Builder)
}
