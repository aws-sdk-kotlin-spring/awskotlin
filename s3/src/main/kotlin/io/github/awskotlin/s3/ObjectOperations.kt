package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.deleteObject
import aws.sdk.kotlin.services.s3.model.DeleteObjectResponse
import aws.sdk.kotlin.services.s3.model.PutObjectResponse
import aws.smithy.kotlin.runtime.content.ByteStream

/**
 * Object-scoped S3 operations. Created via [BucketOperations.object].
 */
class ObjectOperations internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
) {
    /**
     * Uploads [body]; options are set as properties in the optional [configure] lambda
     * ([PutObjectSpec] receiver). A direct suspend terminal that performs the request.
     */
    suspend fun put(body: ByteStream, configure: PutObjectSpec.() -> Unit = {}): PutObjectResponse =
        PutObjectSpec(client, bucket, key, body).apply(configure).execute()

    /**
     * Returns accumulating options for downloading the object. The frequently-used [range]
     * (for example `bytes=0-1023`) is a direct parameter; further options accumulate on the spec.
     * No request is made until [GetObjectSpec.bytes] or [GetObjectSpec.string].
     */
    fun get(range: String? = null): GetObjectSpec = GetObjectSpec(client, bucket, key, range)

    /** Deletes the object. */
    suspend fun delete(): DeleteObjectResponse = client.deleteObject {
        bucket = this@ObjectOperations.bucket
        key = this@ObjectOperations.key
    }
}
