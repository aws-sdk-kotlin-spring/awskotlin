package io.github.awskotlin.s3.autoconfigure

import aws.sdk.kotlin.services.s3.S3Client

/**
 * Callback for customizing the auto-configured [S3Client] beyond region, credentials,
 * endpoint, and path-style defaults. Declare one or more beans; they run in
 * [org.springframework.core.annotation.Order] after the starter applies its defaults.
 */
fun interface S3ClientCustomizer {
    /** Mutates [builder] before the client is built. */
    fun customize(builder: S3Client.Config.Builder)
}
