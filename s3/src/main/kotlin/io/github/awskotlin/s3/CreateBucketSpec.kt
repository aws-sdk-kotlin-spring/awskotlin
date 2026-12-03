package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.createBucket
import aws.sdk.kotlin.services.s3.model.BucketLocationConstraint
import aws.sdk.kotlin.services.s3.model.CreateBucketConfiguration
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Configuration receiver for [BucketAdminOperations.create]. Options are set by calling the
 * option methods inside the create configuration lambda; the internal terminal
 * [execute] creates the bucket. Modeled SDK errors are mapped to [S3ClientException].
 *
 * Not idempotent: conflicts such as `BucketAlreadyOwnedByYou` become
 * [S3ClientException.Code.OPERATION].
 */
class CreateBucketSpec internal constructor(private val client: S3Client, private val bucket: String) {
    private var locationConstraint: BucketLocationConstraint? = null

    /**
     * Sets the bucket location constraint. When unset the client's region applies
     * (no `CreateBucketConfiguration` is sent, as required for `us-east-1`).
     */
    fun locationConstraint(locationConstraint: BucketLocationConstraint) {
        this.locationConstraint = locationConstraint
    }

    /** Creates the bucket with the configured options. */
    internal suspend fun execute(): CreateBucketResult {
        val response = try {
            client.createBucket {
                bucket = this@CreateBucketSpec.bucket
                this@CreateBucketSpec.locationConstraint?.let {
                    createBucketConfiguration = CreateBucketConfiguration { this.locationConstraint = it }
                }
            }
        } catch (e: SdkS3Exception) {
            throw S3ClientException(
                S3ClientException.Code.OPERATION,
                "Failed to create bucket $bucket",
                e
            )
        }
        return CreateBucketResult(location = response.location)
    }
}
