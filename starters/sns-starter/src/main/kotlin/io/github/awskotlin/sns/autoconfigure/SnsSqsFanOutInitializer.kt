package io.github.awskotlin.sns.autoconfigure

import aws.sdk.kotlin.services.sqs.SqsClient
import io.github.awskotlin.sns.SnsSqsFanOut
import io.github.awskotlin.sns.SnsTemplate
import io.github.awskotlin.sns.initializeSnsSqsFanOut
import kotlinx.coroutines.runBlocking
import org.apache.commons.logging.LogFactory
import org.springframework.beans.factory.InitializingBean

/**
 * Initializes every declared [SnsSqsFanOut] bridge during singleton initialization, so the
 * topic, queue, policy and subscription exist before any SQS listener container starts
 * (listener containers resolve their queue URLs in the later lifecycle start phase).
 */
class SnsSqsFanOutInitializer(
    private val sns: SnsTemplate,
    private val sqsClient: SqsClient,
    private val fanOuts: List<SnsSqsFanOut>,
) : InitializingBean {
    private val log = LogFactory.getLog(SnsSqsFanOutInitializer::class.java)

    override fun afterPropertiesSet() {
        if (fanOuts.isEmpty()) return
        runBlocking {
            fanOuts.forEach { fanOut ->
                val result = initializeSnsSqsFanOut(sns, sqsClient, fanOut)
                log.info("SNS -> SQS fan-out ready: topic ${result.topicArn} -> queue ${result.queueUrl}")
            }
        }
    }
}
