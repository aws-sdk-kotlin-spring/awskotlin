package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.copyObject
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.smithy.kotlin.runtime.time.toJvmInstant

/**
 * Configuration receiver for [ObjectOperations.copyTo]. Options are set by calling the
 * option methods inside the copy configuration lambda; the internal terminal [execute]
 * performs the request. Modeled SDK errors are mapped to [S3ClientException].
 *
 * The copy source is sent as `bucket/key`; keys that need URL encoding require the raw
 * `S3Client` instead.
 */
class CopyObjectSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val sourceKey: String,
    private val destinationKey: String
) {
    private var storageClass: StorageClass? = null
    private var metadata: Map<String, String>? = null

    /** Sets the storage class of the copied object. */
    fun storageClass(storageClass: StorageClass) {
        this.storageClass = storageClass
    }

    /** Sets user-defined metadata stored on the copied object. */
    fun metadata(values: Map<String, String>) {
        metadata = values
    }

    /** Copies the object with the configured options. */
    internal suspend fun execute(): CopyObjectResult = mapS3Errors(
        notFoundMessage = "Object not found: s3://$bucket/$sourceKey",
        operationMessage = "Failed to copy s3://$bucket/$sourceKey to s3://$bucket/$destinationKey"
    ) {
        val response = client.copyObject {
            bucket = this@CopyObjectSpec.bucket
            key = this@CopyObjectSpec.destinationKey
            copySource = "${this@CopyObjectSpec.bucket}/${this@CopyObjectSpec.sourceKey}"
            this.storageClass = this@CopyObjectSpec.storageClass
            this.metadata = this@CopyObjectSpec.metadata
        }
        CopyObjectResult(
            lastModified = response.copyObjectResult?.lastModified?.toJvmInstant(),
            eTag = response.copyObjectResult?.eTag,
            versionId = response.versionId
        )
    }
}
