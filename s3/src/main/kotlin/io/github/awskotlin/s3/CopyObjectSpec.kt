package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.copyObject
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.smithy.kotlin.runtime.time.toJvmInstant

/**
 * Accumulating options for a copy created by [ObjectOperations.copyTo]. Options accumulate
 * fluently; the suspend terminal [send] performs the request. SDK exceptions propagate unchanged.
 *
 * The copy source is sent as `bucket/key`; keys that need URL encoding require the raw
 * `S3Client` instead.
 */
class CopyObjectSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val sourceKey: String,
    private val destinationKey: String,
) {
    private var storageClass: StorageClass? = null
    private var metadata: Map<String, String>? = null

    /** Sets the storage class of the copied object. */
    fun storageClass(storageClass: StorageClass): CopyObjectSpec = apply { this.storageClass = storageClass }

    /** Sets user-defined metadata stored on the copied object. */
    fun metadata(values: Map<String, String>): CopyObjectSpec = apply { metadata = values }

    /** Copies the object with the configured options. */
    suspend fun send(): CopyObjectResult {
        val response = client.copyObject {
            bucket = this@CopyObjectSpec.bucket
            key = this@CopyObjectSpec.destinationKey
            copySource = "${this@CopyObjectSpec.bucket}/${this@CopyObjectSpec.sourceKey}"
            this.storageClass = this@CopyObjectSpec.storageClass
            this.metadata = this@CopyObjectSpec.metadata
        }
        return CopyObjectResult(
            lastModified = response.copyObjectResult?.lastModified?.toJvmInstant(),
            eTag = response.copyObjectResult?.eTag,
            versionId = response.versionId,
        )
    }
}
