package io.github.awskotlin.secretsmanager

import aws.sdk.kotlin.services.secretsmanager.SecretsManagerClient
import aws.sdk.kotlin.services.secretsmanager.model.CreateSecretRequest
import aws.sdk.kotlin.services.secretsmanager.model.CreateSecretResponse
import aws.sdk.kotlin.services.secretsmanager.model.DeleteSecretRequest
import aws.sdk.kotlin.services.secretsmanager.model.DeleteSecretResponse
import aws.sdk.kotlin.services.secretsmanager.model.GetSecretValueRequest
import aws.sdk.kotlin.services.secretsmanager.model.GetSecretValueResponse
import aws.sdk.kotlin.services.secretsmanager.model.ResourceNotFoundException
import aws.sdk.kotlin.services.secretsmanager.model.SecretsManagerException
import aws.sdk.kotlin.services.secretsmanager.model.UpdateSecretRequest
import aws.sdk.kotlin.services.secretsmanager.model.UpdateSecretResponse
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SecretsManagerTemplateTest {
    private val client = mockk<SecretsManagerClient>()
    private val template = SecretsManagerTemplate(client)

    @Test
    fun `get string builds GetSecretValueRequest with secretId and returns the secret string`() = runTest {
        val request = slot<GetSecretValueRequest>()
        coEvery { client.getSecretValue(capture(request)) } returns GetSecretValueResponse { secretString = "s3cr3t" }

        val result = template.secret("my-secret").get().string()

        result shouldBe "s3cr3t"
        request.captured.secretId shouldBe "my-secret"
        request.captured.versionId shouldBe null
        request.captured.versionStage shouldBe null
    }

    @Test
    fun `get string returns null for a binary secret`() = runTest {
        coEvery { client.getSecretValue(any<GetSecretValueRequest>()) } returns
            GetSecretValueResponse { secretBinary = byteArrayOf(1, 2, 3) }

        template.secret("my-secret").get().string().shouldBeNull()
    }

    @Test
    fun `get bytes returns the secret binary`() = runTest {
        val bytes = byteArrayOf(1, 2, 3)
        coEvery { client.getSecretValue(any<GetSecretValueRequest>()) } returns
            GetSecretValueResponse { secretBinary = bytes }

        template.secret("my-secret").get().bytes() shouldBe bytes
    }

    @Test
    fun `get passes versionId and versionStage`() = runTest {
        val request = slot<GetSecretValueRequest>()
        coEvery { client.getSecretValue(capture(request)) } returns GetSecretValueResponse { secretString = "v" }

        template.secret("my-secret").get().versionId("v-1").versionStage("AWSCURRENT").string()

        request.captured.versionId shouldBe "v-1"
        request.captured.versionStage shouldBe "AWSCURRENT"
    }

    @Test
    fun `create builds CreateSecretRequest and maps the response`() = runTest {
        val request = slot<CreateSecretRequest>()
        val arn = "arn:aws:secretsmanager:us-east-1:123456789012:secret:my-secret"
        coEvery { client.createSecret(capture(request)) } returns
            CreateSecretResponse {
                this.arn = arn
                name = "my-secret"
                versionId = "v-1"
            }

        val result = template.secret("my-secret").create("s3cr3t").send()

        result shouldBe CreateSecretResult(arn = arn, name = "my-secret", versionId = "v-1")
        request.captured.name shouldBe "my-secret"
        request.captured.secretString shouldBe "s3cr3t"
        request.captured.description shouldBe null
        request.captured.kmsKeyId shouldBe null
        request.captured.forceOverwriteReplicaSecret shouldBe null
    }

    @Test
    fun `create spec applies description kmsKeyId and forceOverwriteReplicaSecret`() = runTest {
        val request = slot<CreateSecretRequest>()
        val arn = "arn:aws:secretsmanager:us-east-1:123456789012:secret:my-secret"
        coEvery { client.createSecret(capture(request)) } returns
            CreateSecretResponse {
                this.arn = arn
                name = "my-secret"
            }

        val result = template.secret("my-secret").create("s3cr3t")
            .description("payments api key")
            .kmsKeyId("alias/payments")
            .forceOverwriteReplicaSecret(true)
            .send()

        result.arn shouldBe arn
        request.captured.name shouldBe "my-secret"
        request.captured.secretString shouldBe "s3cr3t"
        request.captured.description shouldBe "payments api key"
        request.captured.kmsKeyId shouldBe "alias/payments"
        request.captured.forceOverwriteReplicaSecret shouldBe true
    }

    @Test
    fun `create without arn in the response throws IllegalStateException`() = runTest {
        coEvery { client.createSecret(any<CreateSecretRequest>()) } returns
            CreateSecretResponse { name = "my-secret" }

        shouldThrow<IllegalStateException> { template.secret("my-secret").create("v").send() }
    }

    @Test
    fun `update builds UpdateSecretRequest and maps the response`() = runTest {
        val request = slot<UpdateSecretRequest>()
        val arn = "arn:aws:secretsmanager:us-east-1:123456789012:secret:my-secret"
        coEvery { client.updateSecret(capture(request)) } returns
            UpdateSecretResponse {
                this.arn = arn
                name = "my-secret"
                versionId = "v-2"
            }

        val result = template.secret("my-secret").update("n3w-s3cr3t").send()

        result shouldBe UpdateSecretResult(arn = arn, name = "my-secret", versionId = "v-2")
        request.captured.secretId shouldBe "my-secret"
        request.captured.secretString shouldBe "n3w-s3cr3t"
        request.captured.description shouldBe null
        request.captured.kmsKeyId shouldBe null
    }

    @Test
    fun `update spec applies description and kmsKeyId`() = runTest {
        val request = slot<UpdateSecretRequest>()
        val arn = "arn:aws:secretsmanager:us-east-1:123456789012:secret:my-secret"
        coEvery { client.updateSecret(capture(request)) } returns
            UpdateSecretResponse {
                this.arn = arn
                name = "my-secret"
            }

        val result = template.secret("my-secret").update("n3w-s3cr3t")
            .description("rotated payments api key")
            .kmsKeyId("alias/payments")
            .send()

        result.arn shouldBe arn
        request.captured.secretId shouldBe "my-secret"
        request.captured.secretString shouldBe "n3w-s3cr3t"
        request.captured.description shouldBe "rotated payments api key"
        request.captured.kmsKeyId shouldBe "alias/payments"
    }

    @Test
    fun `delete builds DeleteSecretRequest with default options`() = runTest {
        val request = slot<DeleteSecretRequest>()
        coEvery { client.deleteSecret(capture(request)) } returns DeleteSecretResponse { name = "my-secret" }

        template.secret("my-secret").delete().send()

        request.captured.secretId shouldBe "my-secret"
        request.captured.forceDeleteWithoutRecovery shouldBe false
        request.captured.recoveryWindowInDays shouldBe null
    }

    @Test
    fun `delete spec applies forceDeleteWithoutRecovery and recoveryWindowInDays`() = runTest {
        val request = slot<DeleteSecretRequest>()
        coEvery { client.deleteSecret(capture(request)) } returns DeleteSecretResponse { }

        template.secret("my-secret").delete().recoveryWindowInDays(7).send()

        request.captured.recoveryWindowInDays shouldBe 7

        template.secret("my-secret").delete().forceDeleteWithoutRecovery().send()

        request.captured.forceDeleteWithoutRecovery shouldBe true
    }

    @Test
    fun `get propagates ResourceNotFoundException unchanged`() = runTest {
        val failure = ResourceNotFoundException { message = "secret not found" }
        coEvery { client.getSecretValue(any<GetSecretValueRequest>()) } throws failure

        val thrown = shouldThrow<ResourceNotFoundException> { template.secret("missing").get().string() }
        thrown shouldBe failure
    }

    @Test
    fun `create propagates other SDK exceptions unchanged`() = runTest {
        val failure = SecretsManagerException("access denied")
        coEvery { client.createSecret(any<CreateSecretRequest>()) } throws failure

        val thrown = shouldThrow<SecretsManagerException> { template.secret("my-secret").create("v").send() }
        thrown shouldBe failure
    }
}
