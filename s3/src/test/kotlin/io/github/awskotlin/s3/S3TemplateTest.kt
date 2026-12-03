package io.github.awskotlin.s3

import aws.sdk.kotlin.runtime.auth.credentials.StaticCredentialsProvider
import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.BucketAlreadyExists
import aws.sdk.kotlin.services.s3.model.BucketAlreadyOwnedByYou
import aws.sdk.kotlin.services.s3.model.BucketLocationConstraint
import aws.sdk.kotlin.services.s3.model.CopyObjectRequest
import aws.sdk.kotlin.services.s3.model.CopyObjectResponse
import aws.sdk.kotlin.services.s3.model.CreateBucketRequest
import aws.sdk.kotlin.services.s3.model.CreateBucketResponse
import aws.sdk.kotlin.services.s3.model.DeleteObjectRequest
import aws.sdk.kotlin.services.s3.model.DeleteObjectResponse
import aws.sdk.kotlin.services.s3.model.DeleteObjectsRequest
import aws.sdk.kotlin.services.s3.model.DeleteObjectsResponse
import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.sdk.kotlin.services.s3.model.GetObjectResponse
import aws.sdk.kotlin.services.s3.model.HeadBucketRequest
import aws.sdk.kotlin.services.s3.model.HeadBucketResponse
import aws.sdk.kotlin.services.s3.model.HeadObjectRequest
import aws.sdk.kotlin.services.s3.model.HeadObjectResponse
import aws.sdk.kotlin.services.s3.model.ListObjectsV2Request
import aws.sdk.kotlin.services.s3.model.ListObjectsV2Response
import aws.sdk.kotlin.services.s3.model.NoSuchKey
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.model.PutObjectRequest
import aws.sdk.kotlin.services.s3.model.PutObjectResponse
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.smithy.kotlin.runtime.content.ByteStream
import aws.smithy.kotlin.runtime.content.toByteArray
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.minutes
import aws.sdk.kotlin.services.s3.model.CopyObjectResult as SdkCopyObjectResult
import aws.sdk.kotlin.services.s3.model.DeletedObject as SdkDeletedObject
import aws.sdk.kotlin.services.s3.model.Error as S3Error
import aws.sdk.kotlin.services.s3.model.Object as S3Object
import aws.sdk.kotlin.services.s3.model.S3Exception as SdkS3Exception

class S3TemplateTest {
    private val client = mockk<S3Client>()
    private val template = S3Template(client)

    @Test
    fun `bucket exists returns true on successful headBucket`() = runTest {
        val request = slot<HeadBucketRequest>()
        coEvery { client.headBucket(capture(request)) } returns HeadBucketResponse { }

        template.admin().bucket("test-bucket").exists() shouldBe true
        request.captured.bucket shouldBe "test-bucket"
    }

    @Test
    fun `bucket exists returns false on NotFound`() = runTest {
        coEvery { client.headBucket(any<HeadBucketRequest>()) } throws NotFound { }

        template.admin().bucket("missing-bucket").exists() shouldBe false
    }

    @Test
    fun `bucket exists wraps other SDK exceptions as S3ClientException OPERATION`() = runTest {
        val failure = SdkS3Exception("access denied")
        coEvery { client.headBucket(any<HeadBucketRequest>()) } throws failure

        val thrown = shouldThrow<S3ClientException> { template.admin().bucket("test-bucket").exists() }
        thrown.code shouldBe S3ClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }

    @Test
    fun `create builds CreateBucketRequest and returns the create result`() = runTest {
        val request = slot<CreateBucketRequest>()
        coEvery { client.createBucket(capture(request)) } returns CreateBucketResponse { location = "/test-bucket" }

        val result = template.admin().bucket("test-bucket").create()

        result shouldBe CreateBucketResult(location = "/test-bucket")
        request.captured.bucket shouldBe "test-bucket"
        request.captured.createBucketConfiguration.shouldBeNull()
    }

    @Test
    fun `create passes locationConstraint in CreateBucketConfiguration`() = runTest {
        val request = slot<CreateBucketRequest>()
        coEvery { client.createBucket(capture(request)) } returns CreateBucketResponse { }
        val constraint = BucketLocationConstraint.fromValue("eu-west-1")

        template.admin().bucket("test-bucket").create { locationConstraint(constraint) }

        request.captured.createBucketConfiguration?.locationConstraint shouldBe constraint
    }

    @Test
    fun `create wraps BucketAlreadyOwnedByYou as S3ClientException OPERATION`() = runTest {
        val failure = BucketAlreadyOwnedByYou { }
        coEvery { client.createBucket(any<CreateBucketRequest>()) } throws failure

        val thrown = shouldThrow<S3ClientException> { template.admin().bucket("test-bucket").create() }
        thrown.code shouldBe S3ClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }

    @Test
    fun `create wraps BucketAlreadyExists as S3ClientException OPERATION`() = runTest {
        val failure = BucketAlreadyExists { }
        coEvery { client.createBucket(any<CreateBucketRequest>()) } throws failure

        val thrown = shouldThrow<S3ClientException> { template.admin().bucket("test-bucket").create() }
        thrown.code shouldBe S3ClientException.Code.OPERATION
        thrown.cause shouldBe failure
    }

    @Test
    fun `get wraps NoSuchKey as S3ClientException NOT_FOUND`() = runTest {
        val failure = NoSuchKey { }
        coEvery {
            client.getObject(any<GetObjectRequest>(), any<suspend (GetObjectResponse) -> ByteArray?>())
        } throws failure

        val thrown = shouldThrow<S3ClientException> { template.bucket("test-bucket").key("missing.txt").bytes() }
        thrown.code shouldBe S3ClientException.Code.NOT_FOUND
        thrown.cause shouldBe failure
    }

    @Test
    fun `object exists returns true on successful headObject`() = runTest {
        val request = slot<HeadObjectRequest>()
        coEvery { client.headObject(capture(request)) } returns HeadObjectResponse { }

        template.bucket("test-bucket").key("greeting.txt").exists() shouldBe true
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "greeting.txt"
    }

    @Test
    fun `object exists returns false on NotFound`() = runTest {
        coEvery { client.headObject(any<HeadObjectRequest>()) } throws NotFound { }

        template.bucket("test-bucket").key("missing.txt").exists() shouldBe false
    }

    @Test
    fun `list page returns the mapped page and passes prefix and maxKeys`() = runTest {
        val request = slot<ListObjectsV2Request>()
        coEvery { client.listObjectsV2(capture(request)) } returns
            ListObjectsV2Response {
                contents = listOf(S3Object { key = "docs/readme.txt" })
                nextContinuationToken = "token-1"
                keyCount = 1
            }

        val page = template.bucket("test-bucket").list("docs/").maxKeys(10).page()

        page.contents.map { it.key } shouldBe listOf("docs/readme.txt")
        page.nextContinuationToken shouldBe "token-1"
        page.keyCount shouldBe 1
        request.captured.bucket shouldBe "test-bucket"
        request.captured.prefix shouldBe "docs/"
        request.captured.maxKeys shouldBe 10
    }

    @Test
    fun `list without options leaves them unset`() = runTest {
        val request = slot<ListObjectsV2Request>()
        coEvery { client.listObjectsV2(capture(request)) } returns ListObjectsV2Response { }

        template.bucket("test-bucket").list().page()

        request.captured.bucket shouldBe "test-bucket"
        request.captured.prefix.shouldBeNull()
        request.captured.maxKeys.shouldBeNull()
        request.captured.delimiter.shouldBeNull()
        request.captured.continuationToken.shouldBeNull()
        request.captured.startAfter.shouldBeNull()
    }

    @Test
    fun `list passes delimiter continuationToken and startAfter`() = runTest {
        val request = slot<ListObjectsV2Request>()
        coEvery { client.listObjectsV2(capture(request)) } returns ListObjectsV2Response { }

        template.bucket("test-bucket").list()
            .delimiter("/")
            .continuationToken("token-1")
            .startAfter("docs/a.txt")
            .page()

        request.captured.delimiter shouldBe "/"
        request.captured.continuationToken shouldBe "token-1"
        request.captured.startAfter shouldBe "docs/a.txt"
    }

    @Test
    fun `list flow follows continuation tokens and completes after the last page`() = runTest {
        val requests = mutableListOf<ListObjectsV2Request>()
        coEvery { client.listObjectsV2(any<ListObjectsV2Request>()) } coAnswers {
            val request = firstArg<ListObjectsV2Request>()
            requests += request
            when (requests.size) {
                1 ->
                    ListObjectsV2Response {
                        contents = listOf(S3Object { key = "docs/a.txt" }, S3Object { key = "docs/b.txt" })
                        nextContinuationToken = "token-1"
                    }

                else -> ListObjectsV2Response { contents = listOf(S3Object { key = "docs/c.txt" }) }
            }
        }

        val keys = template.bucket("test-bucket").list("docs/").maxKeys(2).flow().map { it.key }.toList()

        keys shouldBe listOf("docs/a.txt", "docs/b.txt", "docs/c.txt")
        requests shouldHaveSize 2
        requests[1].continuationToken shouldBe "token-1"
    }

    @Test
    fun `put String overload builds PutObjectRequest with contentType and maps the response`() = runTest {
        val request = slot<PutObjectRequest>()
        coEvery { client.putObject(capture(request)) } returns PutObjectResponse { eTag = "etag-1" }

        val result = template.bucket("test-bucket").key("greeting.txt")
            .put("hello", "text/plain")

        result shouldBe PutObjectResult(eTag = "etag-1", versionId = null)
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "greeting.txt"
        request.captured.body?.toByteArray() shouldBe "hello".encodeToByteArray()
        request.captured.contentType shouldBe "text/plain"
    }

    @Test
    fun `put ByteArray overload uploads the raw bytes`() = runTest {
        val request = slot<PutObjectRequest>()
        coEvery { client.putObject(capture(request)) } returns PutObjectResponse { }
        val bytes = byteArrayOf(1, 2, 3)

        template.bucket("test-bucket").key("data.bin").put(bytes)

        request.captured.body?.toByteArray() shouldBe bytes
    }

    @Test
    fun `put without options leaves contentType metadata and storageClass unset`() = runTest {
        val request = slot<PutObjectRequest>()
        coEvery { client.putObject(capture(request)) } returns PutObjectResponse { }

        template.bucket("test-bucket").key("greeting.txt").put("hello")

        request.captured.contentType.shouldBeNull()
        request.captured.metadata.shouldBeNull()
        request.captured.storageClass.shouldBeNull()
    }

    @Test
    fun `put passes metadata and storageClass`() = runTest {
        val request = slot<PutObjectRequest>()
        coEvery { client.putObject(capture(request)) } returns PutObjectResponse { }
        val metadata = mapOf("owner" to "team-a", "purpose" to "demo")

        template.bucket("test-bucket").key("greeting.txt")
            .put("hello") {
                metadata(metadata)
                storageClass(StorageClass.StandardIa)
            }

        request.captured.metadata shouldBe metadata
        request.captured.storageClass shouldBe StorageClass.StandardIa
    }

    @Test
    fun `copyTo builds CopyObjectRequest with source and destination and maps the response`() = runTest {
        val request = slot<CopyObjectRequest>()
        coEvery { client.copyObject(capture(request)) } returns
            CopyObjectResponse {
                copyObjectResult = SdkCopyObjectResult { eTag = "etag-2" }
                versionId = "v-9"
            }

        val result = template.bucket("test-bucket").key("src.txt")
            .copyTo("dst.txt") { storageClass(StorageClass.StandardIa) }

        result shouldBe CopyObjectResult(lastModified = null, eTag = "etag-2", versionId = "v-9")
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "dst.txt"
        request.captured.copySource shouldBe "test-bucket/src.txt"
        request.captured.storageClass shouldBe StorageClass.StandardIa
    }

    @Test
    fun `deleteObjects sends all keys and maps deleted and errors`() = runTest {
        val request = slot<DeleteObjectsRequest>()
        coEvery { client.deleteObjects(capture(request)) } returns
            DeleteObjectsResponse {
                deleted =
                    listOf(
                        SdkDeletedObject {
                            key = "a.txt"
                        },
                        SdkDeletedObject {
                            key = "b.txt"
                            versionId = "v1"
                        }
                    )
                errors =
                    listOf(
                        S3Error {
                            key = "c.txt"
                            code = "AccessDenied"
                            message = "nope"
                        }
                    )
            }

        val result = template.bucket("test-bucket").deleteObjects(listOf("a.txt", "b.txt", "c.txt"))

        request.captured.bucket shouldBe "test-bucket"
        request.captured.delete?.objects?.map { it.key } shouldBe listOf("a.txt", "b.txt", "c.txt")
        result.deleted shouldBe
            listOf(
                DeletedObject(key = "a.txt", versionId = null, deleteMarker = false, deleteMarkerVersionId = null),
                DeletedObject(key = "b.txt", versionId = "v1", deleteMarker = false, deleteMarkerVersionId = null)
            )
        result.errors shouldBe
            listOf(
                DeleteError(
                    key = "c.txt",
                    versionId = null,
                    code = "AccessDenied",
                    message = "nope"
                )
            )
    }

    @Test
    fun `delete builds DeleteObjectRequest and returns the delete result`() = runTest {
        val request = slot<DeleteObjectRequest>()
        coEvery { client.deleteObject(capture(request)) } returns
            DeleteObjectResponse {
                deleteMarker = true
                versionId = "v-1"
            }

        val result = template.bucket("test-bucket").key("greeting.txt").delete()

        result shouldBe DeleteObjectResult(deleteMarker = true, versionId = "v-1")
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "greeting.txt"
    }

    @Test
    fun `presignGet returns a presigned URL for the object`() = runTest {
        // Presigning is fully local (endpoint resolution and SigV4 signing); no network call is made.
        val realClient = S3Client {
            region = "us-east-1"
            credentialsProvider =
                StaticCredentialsProvider {
                    accessKeyId = "test"
                    secretAccessKey = "test"
                }
        }
        try {
            val url = S3Template(realClient).bucket("test-bucket").key("greeting.txt").presignGet(15.minutes)

            url.toString() shouldStartWith "https://test-bucket.s3.us-east-1.amazonaws.com/greeting.txt?"
            url.parameters.decodedParameters["X-Amz-Expires"] shouldBe listOf("900")
            url.parameters.decodedParameters["X-Amz-Signature"].shouldNotBeNull()
        } finally {
            realClient.close()
        }
    }

    @Test
    fun `get returns bytes consumed inside the response transform`() = runTest {
        val bytes = "hello world".encodeToByteArray()
        val request = slot<GetObjectRequest>()
        coEvery {
            client.getObject(capture(request), any<suspend (GetObjectResponse) -> ByteArray?>())
        } coAnswers {
            val transform = secondArg<suspend (GetObjectResponse) -> ByteArray?>()
            transform(GetObjectResponse { body = ByteStream.fromBytes(bytes) })
        }

        val result = template.bucket("test-bucket").key("greeting.txt").bytes()

        result shouldBe bytes
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "greeting.txt"
        request.captured.range.shouldBeNull()
        request.captured.versionId.shouldBeNull()
    }

    @Test
    fun `get passes range and versionId`() = runTest {
        val request = slot<GetObjectRequest>()
        coEvery {
            client.getObject(capture(request), any<suspend (GetObjectResponse) -> ByteArray?>())
        } coAnswers {
            val transform = secondArg<suspend (GetObjectResponse) -> ByteArray?>()
            transform(GetObjectResponse { body = ByteStream.fromBytes("part".encodeToByteArray()) })
        }

        template.bucket("test-bucket").key("greeting.txt").bytes(range = "bytes=0-3", versionId = "v-7")

        request.captured.range shouldBe "bytes=0-3"
        request.captured.versionId shouldBe "v-7"
    }

    @Test
    fun `get string decodes the body as UTF-8`() = runTest {
        val text = "héllo wörld"
        coEvery {
            client.getObject(any<GetObjectRequest>(), any<suspend (GetObjectResponse) -> ByteArray?>())
        } coAnswers {
            val transform = secondArg<suspend (GetObjectResponse) -> ByteArray?>()
            transform(GetObjectResponse { body = ByteStream.fromBytes(text.encodeToByteArray()) })
        }

        template.bucket("test-bucket").key("greeting.txt").string() shouldBe text
    }

    @Test
    fun `get string returns null when the response has no body`() = runTest {
        coEvery {
            client.getObject(any<GetObjectRequest>(), any<suspend (GetObjectResponse) -> ByteArray?>())
        } coAnswers {
            val transform = secondArg<suspend (GetObjectResponse) -> ByteArray?>()
            transform(GetObjectResponse { })
        }

        template.bucket("test-bucket").key("greeting.txt").string().shouldBeNull()
    }

    @Test
    fun `list spec factory makes no request until a terminal is called`() = runTest {
        val listSpec = template.bucket("test-bucket").list("docs/").maxKeys(10)
        listSpec.delimiter("/")

        coVerify(exactly = 0) { client.listObjectsV2(any<ListObjectsV2Request>()) }
        coVerify(exactly = 0) { client.putObject(any<PutObjectRequest>()) }
    }
}
