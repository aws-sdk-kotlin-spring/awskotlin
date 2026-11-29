package io.github.awskotlin.s3

/**
 * Result of a batch delete via [BucketOperations.deleteObjects]. Partial failures are
 * reported in [errors] rather than thrown.
 */
data class DeleteObjectsResult(
    /** The objects that were deleted successfully. */
    val deleted: List<DeletedObject>,
    /** The objects that could not be deleted, each with the modeled failure. */
    val errors: List<DeleteError>,
)
