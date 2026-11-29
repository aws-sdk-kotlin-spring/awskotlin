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
 *
 * [put] and [copyTo] are direct suspend terminals that accept an optional trailing
 * configuration lambda for rich options; [get] returns a spec whose terminals
 * [GetObjectSpec.bytes] and [GetObjectSpec.string] perform the request.
 */
class ObjectOperations internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
) {
    /**
     * Uploads the UTF-8 [body]; the commonly-used [contentType] is a direct parameter, and
     * the remaining options are set by calling the option methods in the optional trailing
     * [configure] lambda ([PutObjectSpec] receiver). A direct suspend terminal that returns
     * the put result.
     */
    suspend fun put(
        body: String,
        contentType: String? = null,
        configure: PutObjectSpec.() -> Unit = {}
    ): PutObjectResult = put(ByteStream.fromString(body), contentType, configure)

    /**
     * Uploads the raw [body]; the commonly-used [contentType] is a direct parameter, and
     * the remaining options are set by calling the option methods in the optional trailing
     * [configure] lambda ([PutObjectSpec] receiver). A direct suspend terminal that returns
     * the put result.
     */
    suspend fun put(
        body: ByteArray,
        contentType: String? = null,
        configure: PutObjectSpec.() -> Unit = {},
    ): PutObjectResult = put(ByteStream.fromBytes(body), contentType, configure)

    /**
     * Uploads the file at [path]; the commonly-used [contentType] is a direct parameter,
     * and the remaining options are set by calling the option methods in the optional
     * trailing [configure] lambda ([PutObjectSpec] receiver). A direct suspend terminal
     * that returns the put result.
     */
    suspend fun put(
        body: Path,
        contentType: String? = null,
        configure: PutObjectSpec.() -> Unit = {}
    ): PutObjectResult = put(ByteStream.fromBytes(body.readBytes()), contentType, configure)

    /**
     * Uploads [body]; the commonly-used [contentType] is a direct parameter, and the
     * remaining options are set by calling the option methods in the optional trailing
     * [configure] lambda ([PutObjectSpec] receiver). A direct suspend terminal that returns
     * the put result.
     */
    suspend fun put(
        body: ByteStream,
        contentType: String? = null,
        configure: PutObjectSpec.() -> Unit = {},
    ): PutObjectResult = PutObjectSpec(client, bucket, key, body, contentType).apply(configure).execute()

    /**
     * Returns accumulating options for downloading the object. The frequently-used [range]
     * (for example `bytes=0-1023`) is a direct parameter; further options accumulate on the spec.
     * No request is made until [GetObjectSpec.bytes] or [GetObjectSpec.string].
     */
    fun get(range: String? = null): GetObjectSpec = GetObjectSpec(client, bucket, key, range)

    /**
     * Copies this object to [destinationKey] in the same bucket; options are set by calling
     * the option methods in the optional trailing [configure] lambda ([CopyObjectSpec]
     * receiver). A direct suspend terminal that returns the copy result.
     */
    suspend fun copyTo(destinationKey: String, configure: CopyObjectSpec.() -> Unit = {},): CopyObjectResult =
        CopyObjectSpec(client, bucket, key, destinationKey).apply(configure).execute()

    /**
     * Deletes the object and returns the delete result with the `deleteMarker` flag and
     * `versionId` (populated for versioned buckets).
     */
    suspend fun delete(): DeleteObjectResult {
        val response = client.deleteObject {
            bucket = this@ObjectOperations.bucket
            key = this@ObjectOperations.key
        }
        return DeleteObjectResult(
            deleteMarker = response.deleteMarker == true,
            versionId = response.versionId,
        )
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
