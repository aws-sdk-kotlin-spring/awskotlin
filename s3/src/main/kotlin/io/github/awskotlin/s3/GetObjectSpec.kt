package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.smithy.kotlin.runtime.content.toByteArray

/**
 * Accumulating options for a GetObject request. Created via [ObjectOperations.get].
 *
 * The frequently-used range is a direct parameter on [ObjectOperations.get]; the less-common
 * [versionId] accumulates fluently. [bytes] and [string] execute the request.
 * SDK exceptions propagate unchanged.
 */
class GetObjectSpec internal constructor(
    private val client: S3Client,
    private val bucket: String,
    private val key: String,
    private val range: String? = null,
) {
    private var versionId: String? = null

    /** Requests a specific version of the object. */
    fun versionId(versionId: String): GetObjectSpec = apply { this.versionId = versionId }

    /**
     * Downloads the object content, or returns `null` when the response has no body.
     *
     * The streaming body is consumed inside the SDK response-transform overload so the
     * underlying HTTP connection is released before this method returns.
     */
    suspend fun bytes(): ByteArray? = client.getObject(
        GetObjectRequest {
            bucket = this@GetObjectSpec.bucket
            key = this@GetObjectSpec.key
            this.range = this@GetObjectSpec.range
            this.versionId = this@GetObjectSpec.versionId
        },
    ) { it.body?.toByteArray() }

    /** Downloads the object content decoded as UTF-8 text, or `null` when the response has no body. */
    suspend fun string(): String? = bytes()?.toString(Charsets.UTF_8)
}
