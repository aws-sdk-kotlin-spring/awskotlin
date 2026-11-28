package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.createBucket
import aws.sdk.kotlin.services.s3.headBucket
import aws.sdk.kotlin.services.s3.model.BucketLocationConstraint
import aws.sdk.kotlin.services.s3.model.CreateBucketConfiguration
import aws.sdk.kotlin.services.s3.model.CreateBucketResponse
import aws.sdk.kotlin.services.s3.model.NotFound

/**
 * Bucket-scoped S3 operations. Created via [S3Template.bucket].
 */
class BucketOperations internal constructor(private val client: S3Client, private val bucket: String,) {
    /**
     * Returns `true` when the bucket exists and is accessible.
     *
     * Only [NotFound] (the SDK's modeled HeadBucket 404 error) maps to `false`;
     * every other SDK exception propagates to the caller.
     */
    suspend fun exists(): Boolean = try {
        client.headBucket { bucket = this@BucketOperations.bucket }
        true
    } catch (e: NotFound) {
        false
    }

    /**
     * Creates this bucket. When [locationConstraint] is unset the client's region applies
     * (no `CreateBucketConfiguration` is sent, as required for `us-east-1`).
     *
     * Not idempotent: SDK exceptions such as `BucketAlreadyOwnedByYou` propagate unchanged.
     */
    suspend fun create(locationConstraint: BucketLocationConstraint? = null): CreateBucketResponse =
        client.createBucket {
            bucket = this@BucketOperations.bucket
            locationConstraint?.let {
                createBucketConfiguration = CreateBucketConfiguration { this.locationConstraint = it }
            }
        }

    /**
     * Returns accumulating options for listing objects. The frequently-used [prefix] is a direct
     * parameter; further options accumulate on the spec. No request is made until
     * [ListObjectsSpec.page], which returns a single SDK page (no pagination).
     */
    fun listObjects(prefix: String? = null): ListObjectsSpec = ListObjectsSpec(client, bucket, prefix)

    /** Returns operations scoped to the object [key] in this bucket. No request is made. */
    fun `object`(key: String): ObjectOperations = ObjectOperations(client, bucket, key)
}
