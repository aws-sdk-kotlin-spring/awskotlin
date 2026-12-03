package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.deleteBucket
import aws.sdk.kotlin.services.s3.headBucket
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Administrative S3 operations (create / exists / delete bucket).
 *
 * These map to IAM actions apps often omit in production (prefer CLI / console / IaC).
 * Obtained via [S3Template.admin]. Runtime object I/O stays on [S3Template.bucket].
 *
 * Spring Cloud AWS keeps `createBucket` / `bucketExists` on `S3Operations` itself; here they
 * are grouped under [S3Template.admin] so runtime object APIs stay permission-light.
 */
class S3Admin internal constructor(private val client: S3Client) {
    /** Returns admin operations for [bucket]. No request is made. */
    fun bucket(bucket: String): BucketAdminOperations = BucketAdminOperations(client, bucket)
}

/**
 * Bucket-scoped admin operations: create, exists, delete.
 */
class BucketAdminOperations internal constructor(private val client: S3Client, private val bucket: String) {
    /**
     * Creates this bucket; options are set via [configure] ([CreateBucketSpec]).
     * Not idempotent: conflicts become [S3ClientException.Code.OPERATION].
     */
    suspend fun create(configure: CreateBucketSpec.() -> Unit = {}): CreateBucketResult =
        CreateBucketSpec(client, bucket).apply(configure).execute()

    /**
     * Returns `true` when the bucket exists.
     * Only modeled [NotFound] maps to `false`; other SDK failures become [S3ClientException].
     */
    suspend fun exists(): Boolean = try {
        client.headBucket { bucket = this@BucketAdminOperations.bucket }
        true
    } catch (e: NotFound) {
        false
    } catch (e: SdkS3Exception) {
        throw S3ClientException(
            S3ClientException.Code.OPERATION,
            "Failed to check whether bucket $bucket exists",
            e
        )
    }

    /** Deletes this bucket. Other SDK failures become [S3ClientException.Code.OPERATION]. */
    suspend fun delete() {
        try {
            client.deleteBucket { bucket = this@BucketAdminOperations.bucket }
        } catch (e: SdkS3Exception) {
            when (e) {
                is NotFound ->
                    throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Bucket not found: $bucket", e)

                else ->
                    throw S3ClientException(
                        S3ClientException.Code.OPERATION,
                        "Failed to delete bucket $bucket",
                        e
                    )
            }
        }
    }
}
