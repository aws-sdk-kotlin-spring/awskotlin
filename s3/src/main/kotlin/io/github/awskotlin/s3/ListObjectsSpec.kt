package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.listObjectsV2
import aws.sdk.kotlin.services.s3.model.NoSuchBucket
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import aws.sdk.kotlin.services.s3.model.Object as S3Object
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Accumulating options for a ListObjectsV2 listing created by [BucketOperations.list].
 *
 * The frequently-used prefix is a direct parameter on [BucketOperations.list]; the
 * less-common options accumulate fluently. [page] executes a single request; [flow] follows
 * continuation tokens automatically. Modeled SDK errors are mapped to [S3ClientException].
 */
class ListObjectsSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val prefix: String? = null
) {
    private var maxKeys: Int? = null
    private var delimiter: String? = null
    private var continuationToken: String? = null
    private var startAfter: String? = null

    /** Caps the number of keys returned per page. */
    fun maxKeys(maxKeys: Int): ListObjectsSpec = apply { this.maxKeys = maxKeys }

    /** Groups keys between the prefix and the next occurrence of [delimiter] into common prefixes. */
    fun delimiter(delimiter: String): ListObjectsSpec = apply { this.delimiter = delimiter }

    /** Resumes a truncated listing from the token returned by the previous page. */
    fun continuationToken(token: String): ListObjectsSpec = apply { continuationToken = token }

    /** Starts the listing after [key], regardless of any prefix. */
    fun startAfter(key: String): ListObjectsSpec = apply { startAfter = key }

    /** Executes a single ListObjectsV2 request and returns the mapped page. */
    suspend fun page(): ObjectPage = fetch(null)

    /**
     * Returns a cold flow of all objects matching the configured options. Each page is requested
     * lazily on collection; the flow follows [ObjectPage.nextContinuationToken] and completes after
     * the final page.
     */
    fun flow(): Flow<S3Object> = flow {
        var token: String? = null
        do {
            val page = fetch(token)
            page.contents.forEach { emit(it) }
            token = page.nextContinuationToken
        } while (token != null)
    }

    private suspend fun fetch(token: String?): ObjectPage {
        val response = try {
            client.listObjectsV2 {
                bucket = this@ListObjectsSpec.bucket
                this.prefix = this@ListObjectsSpec.prefix
                this.maxKeys = this@ListObjectsSpec.maxKeys
                this.delimiter = this@ListObjectsSpec.delimiter
                this.continuationToken = token ?: this@ListObjectsSpec.continuationToken
                this.startAfter = this@ListObjectsSpec.startAfter
            }
        } catch (e: SdkS3Exception) {
            when (e) {
                is NoSuchBucket ->
                    throw S3ClientException(S3ClientException.Code.NOT_FOUND, "Bucket not found: $bucket", e)

                else ->
                    throw S3ClientException(
                        S3ClientException.Code.OPERATION,
                        "Failed to list objects in bucket $bucket",
                        e
                    )
            }
        }
        return ObjectPage(
            contents = response.contents.orEmpty(),
            commonPrefixes = response.commonPrefixes.orEmpty().mapNotNull { it.prefix },
            nextContinuationToken = response.nextContinuationToken,
            keyCount = response.keyCount
        )
    }
}
