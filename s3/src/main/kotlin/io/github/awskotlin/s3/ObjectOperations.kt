package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.deleteObject
import aws.sdk.kotlin.services.s3.headObject
import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.presigners.presignGetObject
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.net.url.Url
import java.nio.file.Path
import kotlin.io.path.readBytes
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Object-scoped S3 operations. Created via [BucketOperations.objectAt].
 */
class ObjectOperations internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
) {
    /**
     * Returns accumulating options for uploading the UTF-8 [body]. No request is made until
     * [PutObjectSpec.send].
     */
    fun put(body: String): PutObjectSpec = put(ByteStream.fromString(body))

    /** Returns accumulating options for uploading the raw [body]. No request is made until [PutObjectSpec.send]. */
    fun put(body: ByteArray): PutObjectSpec = put(ByteStream.fromBytes(body))

    /** Returns accumulating options for uploading the file at [path]. No request is made until [PutObjectSpec.send]. */
    fun put(body: Path): PutObjectSpec = put(ByteStream.fromBytes(body.readBytes()))

    /** Returns accumulating options for uploading [body]. No request is made until [PutObjectSpec.send]. */
    fun put(body: ByteStream): PutObjectSpec = PutObjectSpec(client, bucket, key, body)

    /**
     * Returns accumulating options for downloading the object. The frequently-used [range]
     * (for example `bytes=0-1023`) is a direct parameter; further options accumulate on the spec.
     * No request is made until [GetObjectSpec.bytes] or [GetObjectSpec.string].
     */
    fun get(range: String? = null): GetObjectSpec = GetObjectSpec(client, bucket, key, range)

    /**
     * Returns accumulating options for copying this object to [destinationKey] in the same bucket.
     * No request is made until [CopyObjectSpec.send].
     */
    fun copyTo(destinationKey: String): CopyObjectSpec = CopyObjectSpec(client, bucket, key, destinationKey)

    /** Deletes the object. */
    suspend fun delete() {
        client.deleteObject {
            bucket = this@ObjectOperations.bucket
            key = this@ObjectOperations.key
        }
    }

    /**
     * Returns `true` when the object exists.
     *
     * Only [NotFound] (the SDK's modeled HeadObject 404 error) maps to `false`;
     * every other SDK exception propagates to the caller.
     */
    suspend fun exists(): Boolean = try {
        client.headObject {
            bucket = this@ObjectOperations.bucket
            key = this@ObjectOperations.key
        }
        true
    } catch (e: NotFound) {
        false
    }

    /**
     * Returns a presigned URL for downloading this object, valid for [duration] (default 15 minutes).
     * The request is signed locally; no network call is made.
     */
    suspend fun presignGet(duration: Duration = 15.minutes): Url = client.presignGetObject(
        GetObjectRequest {
            bucket = this@ObjectOperations.bucket
            key = this@ObjectOperations.key
        },
        duration,
    ).url
}
