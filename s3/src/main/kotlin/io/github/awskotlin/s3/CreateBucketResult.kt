package io.github.awskotlin.s3

/** Result of creating a bucket via [BucketAdminOperations.create]. */
data class CreateBucketResult(
    /** Location returned by CreateBucket, when present (for example `/bucket-name`). */
    val location: String?
)
