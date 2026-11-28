package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.listObjectsV2
import aws.sdk.kotlin.services.s3.model.ListObjectsV2Response

/**
 * Accumulating options for a single ListObjectsV2 request. Created via [BucketOperations.listObjects].
 *
 * The frequently-used prefix is a direct parameter on [BucketOperations.listObjects]; the
 * less-common options accumulate fluently. [page] executes the request. SDK exceptions propagate unchanged.
 */
class ListObjectsSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val prefix: String? = null,
) {
    private var maxKeys: Int? = null
    private var delimiter: String? = null
    private var continuationToken: String? = null
    private var startAfter: String? = null

    /** Caps the number of keys returned in the page. */
    fun maxKeys(maxKeys: Int): ListObjectsSpec = apply { this.maxKeys = maxKeys }

    /** Groups keys between the prefix and the next occurrence of [delimiter] into common prefixes. */
    fun delimiter(delimiter: String): ListObjectsSpec = apply { this.delimiter = delimiter }

    /** Resumes a truncated listing from the token returned by the previous page. */
    fun continuationToken(token: String): ListObjectsSpec = apply { this.continuationToken = token }

    /** Starts the listing after [key], regardless of any prefix. */
    fun startAfter(key: String): ListObjectsSpec = apply { this.startAfter = key }

    /** Executes the request, returning a single SDK page (no pagination). */
    suspend fun page(): ListObjectsV2Response = client.listObjectsV2 {
        bucket = this@ListObjectsSpec.bucket
        this.prefix = this@ListObjectsSpec.prefix
        this.maxKeys = this@ListObjectsSpec.maxKeys
        this.delimiter = this@ListObjectsSpec.delimiter
        this.continuationToken = this@ListObjectsSpec.continuationToken
        this.startAfter = this@ListObjectsSpec.startAfter
    }
}
