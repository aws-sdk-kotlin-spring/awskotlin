package io.github.awskotlin.s3

import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.model.BucketAlreadyExists
import aws.sdk.kotlin.services.s3.model.BucketAlreadyOwnedByYou
import aws.sdk.kotlin.services.s3.model.BucketLocationConstraint
import aws.sdk.kotlin.services.s3.model.CreateBucketRequest
import aws.sdk.kotlin.services.s3.model.CreateBucketResponse
import aws.sdk.kotlin.services.s3.model.DeleteObjectRequest
import aws.sdk.kotlin.services.s3.model.DeleteObjectResponse
import aws.sdk.kotlin.services.s3.model.GetObjectRequest
import aws.sdk.kotlin.services.s3.model.GetObjectResponse
import aws.sdk.kotlin.services.s3.model.HeadBucketRequest
import aws.sdk.kotlin.services.s3.model.HeadBucketResponse
import aws.sdk.kotlin.services.s3.model.ListObjectsV2Request
import aws.sdk.kotlin.services.s3.model.ListObjectsV2Response
import aws.sdk.kotlin.services.s3.model.NotFound
import aws.sdk.kotlin.services.s3.model.PutObjectRequest
import aws.sdk.kotlin.services.s3.model.PutObjectResponse
import aws.sdk.kotlin.services.s3.model.S3Exception
import aws.sdk.kotlin.services.s3.model.StorageClass
import aws.smithy.kotlin.runtime.content.ByteStream
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import aws.sdk.kotlin.services.s3.model.Object as S3Object

class S3TemplateTest {
    private val client = mockk<S3Client>()
    private val template = S3Template(client)

    @Test
    fun `bucket exists returns true on successful headBucket`() = runTest {
        val request = slot<HeadBucketRequest>()
        coEvery { client.headBucket(capture(request)) } returns HeadBucketResponse { }

        template.bucket("test-bucket").exists() shouldBe true
        request.captured.bucket shouldBe "test-bucket"
    }

    @Test
    fun `bucket exists returns false on NotFound`() = runTest {
        coEvery { client.headBucket(any<HeadBucketRequest>()) } throws NotFound { }

        template.bucket("missing-bucket").exists() shouldBe false
    }

    @Test
    fun `bucket exists propagates other SDK exceptions`() = runTest {
        val failure = S3Exception("access denied")
        coEvery { client.headBucket(any<HeadBucketRequest>()) } throws failure

        val thrown = shouldThrow<S3Exception> { template.bucket("test-bucket").exists() }
        thrown shouldBe failure
    }

    @Test
    fun `listObjects returns the SDK response and passes prefix and maxKeys`() = runTest {
        val request = slot<ListObjectsV2Request>()
        val response =
            ListObjectsV2Response {
                contents = listOf(S3Object { key = "docs/readme.txt" })
            }
        coEvery { client.listObjectsV2(capture(request)) } returns response

        val result = template.bucket("test-bucket").listObjects("docs/").maxKeys(10).page()

        result shouldBe response
        request.captured.bucket shouldBe "test-bucket"
        request.captured.prefix shouldBe "docs/"
        request.captured.maxKeys shouldBe 10
    }

    @Test
    fun `listObjects without options leaves them unset`() = runTest {
        val request = slot<ListObjectsV2Request>()
        coEvery { client.listObjectsV2(capture(request)) } returns ListObjectsV2Response { }

        template.bucket("test-bucket").listObjects().page()

        request.captured.bucket shouldBe "test-bucket"
        request.captured.prefix.shouldBeNull()
        request.captured.maxKeys.shouldBeNull()
        request.captured.delimiter.shouldBeNull()
        request.captured.continuationToken.shouldBeNull()
        request.captured.startAfter.shouldBeNull()
    }

    @Test
    fun `listObjects passes delimiter continuationToken and startAfter`() = runTest {
        val request = slot<ListObjectsV2Request>()
        coEvery { client.listObjectsV2(capture(request)) } returns ListObjectsV2Response { }

        template.bucket("test-bucket").listObjects()
            .delimiter("/")
            .continuationToken("token-1")
            .startAfter("docs/a.txt")
            .page()

        request.captured.delimiter shouldBe "/"
        request.captured.continuationToken shouldBe "token-1"
        request.captured.startAfter shouldBe "docs/a.txt"
    }

    @Test
    fun `put builds PutObjectRequest with bucket key body and contentType`() = runTest {
        val request = slot<PutObjectRequest>()
        val response = PutObjectResponse { eTag = "etag-1" }
        coEvery { client.putObject(capture(request)) } returns response
        val body = ByteStream.fromBytes("hello".encodeToByteArray())

        val result = template.bucket("test-bucket").`object`("greeting.txt")
            .put(body) { contentType = "text/plain" }

        result shouldBe response
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "greeting.txt"
        request.captured.body shouldBe body
        request.captured.contentType shouldBe "text/plain"
    }

    @Test
    fun `put without options leaves contentType metadata and storageClass unset`() = runTest {
        val request = slot<PutObjectRequest>()
        coEvery { client.putObject(capture(request)) } returns PutObjectResponse { }

        template.bucket("test-bucket").`object`("greeting.txt").put(ByteStream.fromBytes(byteArrayOf()))

        request.captured.contentType.shouldBeNull()
        request.captured.metadata.shouldBeNull()
        request.captured.storageClass.shouldBeNull()
    }

    @Test
    fun `put passes metadata and storageClass`() = runTest {
        val request = slot<PutObjectRequest>()
        coEvery { client.putObject(capture(request)) } returns PutObjectResponse { }
        val metadata = mapOf("owner" to "team-a", "purpose" to "demo")

        template.bucket("test-bucket").`object`("greeting.txt")
            .put(ByteStream.fromBytes("hello".encodeToByteArray())) {
                this.metadata = metadata
                storageClass = StorageClass.StandardIa
            }

        request.captured.metadata shouldBe metadata
        request.captured.storageClass shouldBe StorageClass.StandardIa
    }

    @Test
    fun `delete builds DeleteObjectRequest with bucket and key`() = runTest {
        val request = slot<DeleteObjectRequest>()
        val response = DeleteObjectResponse { }
        coEvery { client.deleteObject(capture(request)) } returns response

        val result = template.bucket("test-bucket").`object`("greeting.txt").delete()

        result shouldBe response
        request.captured.bucket shouldBe "test-bucket"
        request.captured.key shouldBe "greeting.txt"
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

        val result = template.bucket("test-bucket").`object`("greeting.txt").get().bytes()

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

        template.bucket("test-bucket").`object`("greeting.txt").get("bytes=0-3").versionId("v-7").bytes()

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

        template.bucket("test-bucket").`object`("greeting.txt").get().string() shouldBe text
    }

    @Test
    fun `get string returns null when the response has no body`() = runTest {
        coEvery {
            client.getObject(any<GetObjectRequest>(), any<suspend (GetObjectResponse) -> ByteArray?>())
        } coAnswers {
            val transform = secondArg<suspend (GetObjectResponse) -> ByteArray?>()
            transform(GetObjectResponse { })
        }

        template.bucket("test-bucket").`object`("greeting.txt").get().string().shouldBeNull()
    }

    @Test
    fun `get returns null when the response has no body`() = runTest {
        coEvery {
            client.getObject(any<GetObjectRequest>(), any<suspend (GetObjectResponse) -> ByteArray?>())
        } coAnswers {
            val transform = secondArg<suspend (GetObjectResponse) -> ByteArray?>()
            transform(GetObjectResponse { })
        }

        template.bucket("test-bucket").`object`("greeting.txt").get().bytes().shouldBeNull()
    }

    @Test
    fun `spec factories make no request until a terminal is called`() = runTest {
        val bucket = template.bucket("test-bucket")

        val listSpec = bucket.listObjects("docs/").maxKeys(10)
        val getSpec = bucket.`object`("greeting.txt").get("bytes=0-4")

        listSpec.delimiter("/")
        getSpec.versionId("v-1")

        coVerify(exactly = 0) { client.listObjectsV2(any<ListObjectsV2Request>()) }
        coVerify(exactly = 0) {
            client.getObject(any<GetObjectRequest>(), any<suspend (GetObjectResponse) -> ByteArray?>())
        }
    }

    @Test
    fun `create builds CreateBucketRequest with bucket and no configuration`() = runTest {
        val request = slot<CreateBucketRequest>()
        val response = CreateBucketResponse { location = "/test-bucket" }
        coEvery { client.createBucket(capture(request)) } returns response

        val result = template.bucket("test-bucket").create()

        result shouldBe response
        request.captured.bucket shouldBe "test-bucket"
        request.captured.createBucketConfiguration.shouldBeNull()
    }

    @Test
    fun `create passes locationConstraint in CreateBucketConfiguration`() = runTest {
        val request = slot<CreateBucketRequest>()
        coEvery { client.createBucket(capture(request)) } returns CreateBucketResponse { }
        val constraint = BucketLocationConstraint.fromValue("eu-west-1")

        template.bucket("test-bucket").create(constraint)

        request.captured.createBucketConfiguration?.locationConstraint shouldBe constraint
    }

    @Test
    fun `create propagates SDK exceptions unchanged`() = runTest {
        val failure = S3Exception("bucket already owned")
        coEvery { client.createBucket(any<CreateBucketRequest>()) } throws failure

        val thrown = shouldThrow<S3Exception> { template.bucket("test-bucket").create() }
        thrown shouldBe failure
    }

    @Test
    fun `create propagates BucketAlreadyOwnedByYou unchanged`() = runTest {
        val failure = BucketAlreadyOwnedByYou { }
        coEvery { client.createBucket(any<CreateBucketRequest>()) } throws failure

        val thrown = shouldThrow<BucketAlreadyOwnedByYou> { template.bucket("test-bucket").create() }
        thrown shouldBe failure
    }

    @Test
    fun `create propagates BucketAlreadyExists unchanged`() = runTest {
        val failure = BucketAlreadyExists { }
        coEvery { client.createBucket(any<CreateBucketRequest>()) } throws failure

        val thrown = shouldThrow<BucketAlreadyExists> { template.bucket("test-bucket").create() }
        thrown shouldBe failure
    }
}
