package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.deleteObject
import aws.sdk.kotlin.services.s3.headObject
import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.sdk.kotlin.services.s3.model.NoSuchBucket
import aws.sdk.kotlin.services.s3.model.NoSuchKey
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.presigners.presignGetObject
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.content.toByteArray
import aws.smithy.kotlin.runtime.net.url.Url
import java.nio.file.Path
import kotlin.io.path.readBytes
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Object-scoped S3 operations. Created via [BucketOperations.key].
 *
 * [put] and [copyTo] are direct suspend terminals that accept an optional trailing
 * configuration lambda for rich options. [bytes] and [string] download the object;
 * optional [range] and [versionId] cover the less-common GetObject options. Modeled
 * SDK errors are mapped to [S3ClientException] with the original cause preserved.
 */
class ObjectOperations internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String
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
        configure: PutObjectSpec.() -> Unit = {}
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
        configure: PutObjectSpec.() -> Unit = {}
    ): PutObjectResult = PutObjectSpec(client, bucket, key, body, contentType).apply(configure).execute()

    /**
     * Downloads the object content, or returns `null` when the response has no body.
     *
     * The optional [range] (for example `bytes=0-1023`) and [versionId] cover the less-common
     * GetObject options. The streaming body is consumed inside the SDK response-transform
     * overload so the underlying HTTP connection is released before this method returns.
     */
    suspend fun bytes(range: String? = null, versionId: String? = null): ByteArray? = try {
        client.getObject(
            GetObjectRequest {
                bucket = this@ObjectOperations.bucket
                key = this@ObjectOperations.key
                this.range = range
                this.versionId = versionId
            }
        ) { it.body?.toByteArray() }
    } catch (e: NoSuchKey) {
        throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Object not found: s3://$bucket/$key", e)
    } catch (e: NoSuchBucket) {
        throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Object not found: s3://$bucket/$key", e)
    } catch (e: NotFound) {
        throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Object not found: s3://$bucket/$key", e)
    } catch (e: SdkS3Exception) {
        throw S3ClientException(
            S3ClientException.Code.OPERATION,
            "Failed to get object s3://$bucket/$key",
            e
        )
    }

    /**
     * Downloads the object content decoded as UTF-8 text, or `null` when the response has no body.
     * See [bytes] for [range] and [versionId].
     */
    suspend fun string(range: String? = null, versionId: String? = null): String? =
        bytes(range, versionId)?.toString(Charsets.UTF_8)

    /**
     * Copies this object to [destinationKey] in the same bucket; options are set by calling
     * the option methods in the optional trailing [configure] lambda ([CopyObjectSpec]
     * receiver). A direct suspend terminal that returns the copy result.
     */
    suspend fun copyTo(destinationKey: String, configure: CopyObjectSpec.() -> Unit = {}): CopyObjectResult =
        CopyObjectSpec(client, bucket, key, destinationKey).apply(configure).execute()

    /**
     * Deletes the object and returns the delete result with the `deleteMarker` flag and
     * `versionId` (populated for versioned buckets).
     */
    suspend fun delete(): DeleteObjectResult {
        val response = try {
            client.deleteObject {
                bucket = this@ObjectOperations.bucket
                key = this@ObjectOperations.key
            }
        } catch (e: NoSuchKey) {
            throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Object not found: s3://$bucket/$key", e)
        } catch (e: NoSuchBucket) {
            throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Object not found: s3://$bucket/$key", e)
        } catch (e: NotFound) {
            throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Object not found: s3://$bucket/$key", e)
        } catch (e: SdkS3Exception) {
            throw S3ClientException(
                S3ClientException.Code.OPERATION,
                "Failed to delete object s3://$bucket/$key",
                e
            )
        }
        return DeleteObjectResult(
            deleteMarker = response.deleteMarker == true,
            versionId = response.versionId
        )
    }

    /**
     * Returns `true` when the object exists.
     *
     * Only [NotFound] (the SDK's modeled HeadObject 404 error) maps to `false`;
     * other [SdkS3Exception]s are wrapped as [S3ClientException.Code.OPERATION].
     */
    suspend fun exists(): Boolean = try {
        client.headObject {
            bucket = this@ObjectOperations.bucket
            key = this@ObjectOperations.key
        }
        true
    } catch (e: NotFound) {
        false
    } catch (e: SdkS3Exception) {
        throw S3ClientException(
            S3ClientException.Code.OPERATION,
            "Failed to check whether object s3://$bucket/$key exists",
            e
        )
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
        duration
    ).url
}
