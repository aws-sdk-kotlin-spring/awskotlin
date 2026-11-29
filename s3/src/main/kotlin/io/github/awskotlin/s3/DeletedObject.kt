package io.github.awskotlin.s3

/** An object deleted by [BucketOperations.deleteObjects]. */
data class DeletedObject(
    /** The object key. */
    val key: String,
    /** The version id of the deleted object version, when the bucket is versioned. */
    val versionId: String?,
    /** `true` when a delete marker was created. */
    val deleteMarker: Boolean,
    /** The version id of the delete marker, when one was created. */
    val deleteMarkerVersionId: String?,
)
