package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.model.NoSuchBucket
import aws.sdk.kotlin.services.s3.model.NoSuchKey
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

/**
 * Runs [block] and maps modeled S3 not-found errors to [S3ClientException.Code.NOT_FOUND]
 * and other [SdkS3Exception]s to [S3ClientException.Code.OPERATION], preserving [cause].
 */
internal suspend inline fun <T> mapS3Errors(
    notFoundMessage: String,
    operationMessage: String,
    block: suspend () -> T
): T = try {
    block()
} catch (e: NotFound) {
    throw S3ClientException(S3ClientException.Code.NOT_FOUND, notFoundMessage, e)
} catch (e: NoSuchKey) {
    throw S3ClientException(S3ClientException.Code.NOT_FOUND, notFoundMessage, e)
} catch (e: NoSuchBucket) {
    throw S3ClientException(S3ClientException.Code.NOT_FOUND, notFoundMessage, e)
} catch (e: SdkS3Exception) {
    throw S3ClientException(S3ClientException.Code.OPERATION, operationMessage, e)
}
