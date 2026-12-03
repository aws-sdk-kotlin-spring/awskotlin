package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.deleteBucket
import aws.sdk.kotlin.services.s3.headBucket
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Entry point for fluent S3 operations backed by the AWS SDK for Kotlin [S3Client].
 *
 * Runtime object I/O: [bucket] → [BucketOperations.key].
 * Administrative bucket ops (prefer CLI / console / IaC in production): [createBucket],
 * [bucketExists], [deleteBucket] — same naming as Spring Cloud AWS `S3Operations`.
 */
class S3Template(private val client: S3Client) {
    /** Returns operations scoped to [bucket]. No request is made. */
    fun bucket(bucket: String): BucketOperations = BucketOperations(client, bucket)

    /**
     * Creates [bucket]; options via [configure] ([CreateBucketSpec]).
     * Not idempotent: conflicts become [S3ClientException.Code.OPERATION].
     */
    suspend fun createBucket(bucket: String, configure: CreateBucketSpec.() -> Unit = {}): CreateBucketResult =
        CreateBucketSpec(client, bucket).apply(configure).execute()

    /**
     * Returns `true` when [bucket] exists.
     * Only modeled [NotFound] maps to `false`; other SDK failures become [S3ClientException].
     */
    suspend fun bucketExists(bucket: String): Boolean = try {
        client.headBucket { this.bucket = bucket }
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

    /** Deletes [bucket]. Modeled not-found becomes [S3ClientException.Code.NOT_FOUND]. */
    suspend fun deleteBucket(bucket: String) {
        try {
            client.deleteBucket { this.bucket = bucket }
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
