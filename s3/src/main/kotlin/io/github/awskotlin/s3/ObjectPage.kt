package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.model.Object as S3Object

/** A single page of a listing returned by [ListObjectsSpec.page]. */
data class ObjectPage(
    /** The objects on this page. */
    val contents: List<S3Object>,
    /** The common prefixes between the prefix and each occurrence of the delimiter. */
    val commonPrefixes: List<String>,
    /** The token for the next page, present only when the listing is truncated. */
    val nextContinuationToken: String?,
    /** The number of keys returned on this page. */
    val keyCount: Int?
)
