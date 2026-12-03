package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client

/**
 * Entry point for fluent S3 operations backed by the AWS SDK for Kotlin [S3Client].
 *
 * Runtime object I/O: [bucket] → [BucketOperations.key].
 * Administrative bucket create / exists / delete: [admin] → [S3Admin.bucket].
 */
class S3Template(private val client: S3Client) {
    /** Returns operations scoped to [bucket]. No request is made. */
    fun bucket(bucket: String): BucketOperations = BucketOperations(client, bucket)

    /** Returns administrative operations (create / exists / delete bucket). */
    fun admin(): S3Admin = S3Admin(client)
}
