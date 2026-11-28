package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.PutObjectResponse
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.sdk.kotlin.services.s3.putObject
import aws.smithy.kotlin.runtime.content.ByteStream

/**
 * Configuration receiver for [ObjectOperations.put]. Options are set as properties inside
 * the put configuration lambda; the internal terminal [execute] performs the request.
 * SDK exceptions propagate unchanged.
 */
class PutObjectSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
    private val body: ByteStream,
) {
    /** The MIME type of the object content. */
    var contentType: String? = null

    /** User-defined metadata stored alongside the object. */
    var metadata: Map<String, String>? = null

    /** The storage class, for example [StorageClass.StandardIa]. */
    var storageClass: StorageClass? = null

    internal suspend fun execute(): PutObjectResponse = client.putObject {
        bucket = this@PutObjectSpec.bucket
        key = this@PutObjectSpec.key
        this.body = this@PutObjectSpec.body
        this.contentType = this@PutObjectSpec.contentType
        this.metadata = this@PutObjectSpec.metadata
        this.storageClass = this@PutObjectSpec.storageClass
    }
}
