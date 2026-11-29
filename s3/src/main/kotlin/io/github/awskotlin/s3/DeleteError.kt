package io.github.awskotlin.s3

/** An object that [BucketOperations.deleteObjects] failed to delete. */
data class DeleteError(
    /** The object key. */
    val key: String?,
    /** The version id of the object version, when the bucket is versioned. */
    val versionId: String?,
    /** The modeled error code, for example `AccessDenied`. */
    val code: String?,
    /** The modeled error message. */
    val message: String?,
)
