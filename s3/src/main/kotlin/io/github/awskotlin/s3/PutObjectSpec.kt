package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.sdk.kotlin.services.s3.putObject
import aws.smithy.kotlin.runtime.content.ByteStream

/**
 * Configuration receiver for [ObjectOperations.put]. The commonly-used content type is a
 * direct parameter on [ObjectOperations.put]; the remaining options are set by calling
 * the option methods inside the put configuration lambda. The internal terminal
 * [execute] performs the request. Modeled SDK errors are mapped to [S3ClientException].
 */
class PutObjectSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
    private val body: ByteStream,
    private val contentType: String?
) {
    private var metadata: Map<String, String>? = null
    private var storageClass: StorageClass? = null

    /** Sets user-defined metadata stored alongside the object. */
    fun metadata(values: Map<String, String>) {
        metadata = values
    }

    /** Sets the storage class, for example [StorageClass.StandardIa]. */
    fun storageClass(storageClass: StorageClass) {
        this.storageClass = storageClass
    }

    /** Uploads the object with the configured options. */
    internal suspend fun execute(): PutObjectResult = mapS3Errors(
        notFoundMessage = "Bucket or object not found: s3://$bucket/$key",
        operationMessage = "Failed to put object s3://$bucket/$key"
    ) {
        val response = client.putObject {
            bucket = this@PutObjectSpec.bucket
            key = this@PutObjectSpec.key
            this.body = this@PutObjectSpec.body
            this.contentType = this@PutObjectSpec.contentType
            this.metadata = this@PutObjectSpec.metadata
            this.storageClass = this@PutObjectSpec.storageClass
        }
        PutObjectResult(
            eTag = response.eTag,
            versionId = response.versionId
        )
    }
}
