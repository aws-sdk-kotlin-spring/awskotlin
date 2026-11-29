package io.github.awskotlin.s3

import java.time.Instant

/** Result of copying an object via [ObjectOperations.copyTo]. */
data class CopyObjectResult(
    /** When the copied object was last modified. */
    val lastModified: Instant?,
    /** The entity tag of the copied object. */
    val eTag: String?,
    /** The version id when the bucket is versioned. */
    val versionId: String?,
)
