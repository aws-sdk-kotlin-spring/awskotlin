package io.github.awskotlin.s3

/** Result of deleting an object via [ObjectOperations.delete]. */
data class DeleteObjectResult(
    /** `true` when a delete marker was created (versioned buckets). */
    val deleteMarker: Boolean,
    /** The version id of the deleted object version, when the bucket is versioned. */
    val versionId: String?,
)
