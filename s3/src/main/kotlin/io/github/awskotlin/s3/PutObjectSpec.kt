package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.sdk.kotlin.services.s3.putObject
import aws.smithy.kotlin.runtime.content.ByteStream

/**
 * Accumulating options for an upload created by [ObjectOperations.put]. Options accumulate
 * fluently; the suspend terminal [send] performs the request. SDK exceptions propagate unchanged.
 */
class PutObjectSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
    private val body: ByteStream,
) {
    private var contentType: String? = null
    private var metadata: Map<String, String>? = null
    private var storageClass: StorageClass? = null

    /** Sets the MIME type of the object content. */
    fun contentType(mime: String): PutObjectSpec = apply { contentType = mime }

    /** Sets user-defined metadata stored alongside the object. */
    fun metadata(values: Map<String, String>): PutObjectSpec = apply { metadata = values }

    /** Sets the storage class, for example [StorageClass.StandardIa]. */
    fun storageClass(storageClass: StorageClass): PutObjectSpec = apply { this.storageClass = storageClass }

    /** Uploads the object with the configured options. */
    suspend fun send(): PutObjectResult {
        val response = client.putObject {
            bucket = this@PutObjectSpec.bucket
            key = this@PutObjectSpec.key
            this.body = this@PutObjectSpec.body
            this.contentType = this@PutObjectSpec.contentType
            this.metadata = this@PutObjectSpec.metadata
            this.storageClass = this@PutObjectSpec.storageClass
        }
        return PutObjectResult(
            eTag = response.eTag,
            versionId = response.versionId,
        )
    }
}
