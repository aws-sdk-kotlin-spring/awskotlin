package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.deleteObjects
import aws.sdk.kotlin.services.s3.model.Delete
import aws.sdk.kotlin.services.s3.model.NoSuchBucket
import aws.sdk.kotlin.services.s3.model.ObjectIdentifier
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Bucket-scoped S3 operations for runtime object I/O. Created via [S3Template.bucket].
 *
 * Bucket create / exists / delete live on [S3Template.createBucket],
 * [S3Template.bucketExists], and [S3Template.deleteBucket].
 *
 * Modeled SDK errors are mapped to [S3ClientException] with the original cause preserved.
 */
class BucketOperations internal constructor(private val client: S3Client, private val bucket: String) {
    /**
     * Returns accumulating options for listing objects. The frequently-used [prefix] is a direct
     * parameter; further options accumulate on the spec. No request is made until
     * [ListObjectsSpec.page] (a single page) or [ListObjectsSpec.flow] (auto-paginated).
     */
    fun list(prefix: String? = null): ListObjectsSpec = ListObjectsSpec(client, bucket, prefix)

    /**
     * Deletes the objects with the given [keys] in a single batch request.
     *
     * Partial failures are reported in [DeleteObjectsResult.errors] rather than thrown;
     * request-level SDK failures are mapped to [S3ClientException].
     */
    suspend fun deleteObjects(keys: List<String>): DeleteObjectsResult {
        val response = try {
            client.deleteObjects {
                bucket = this@BucketOperations.bucket
                delete = Delete {
                    objects = keys.map { key -> ObjectIdentifier { this.key = key } }
                }
            }
        } catch (e: SdkS3Exception) {
            when (e) {
                is NoSuchBucket ->
                    throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Bucket not found: $bucket", e)

                else ->
                    throw S3ClientException(
                        S3ClientException.Code.OPERATION,
                        "Failed to delete objects in bucket $bucket",
                        e
                    )
            }
        }
        return DeleteObjectsResult(
            deleted = response.deleted.orEmpty().map {
                DeletedObject(
                    key = it.key ?: "",
                    versionId = it.versionId,
                    deleteMarker = it.deleteMarker == true,
                    deleteMarkerVersionId = it.deleteMarkerVersionId
                )
            },
            errors = response.errors.orEmpty().map {
                DeleteError(
                    key = it.key,
                    versionId = it.versionId,
                    code = it.code,
                    message = it.message
                )
            }
        )
    }

    /** Returns operations scoped to the object [key] in this bucket. No request is made. */
    fun key(key: String): ObjectOperations = ObjectOperations(client, bucket, key)
}
