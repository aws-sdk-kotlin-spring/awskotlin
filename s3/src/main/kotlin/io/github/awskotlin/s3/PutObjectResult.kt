package io.github.awskotlin.s3

/** Result of uploading an object via [ObjectOperations.put]. */
data class PutObjectResult(
    /** The entity tag of the stored object. */
    val eTag: String?,
    /** The version id when the bucket is versioned. */
    val versionId: String?,
)
