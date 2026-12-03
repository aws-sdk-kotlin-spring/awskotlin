package io.github.awskotlin.sqs.autoconfigure

import org.springframework.boot.autoconfigure.condition.ConditionMessage
import org.springframework.boot.autoconfigure.condition.ConditionOutcome
import org.springframework.boot.autoconfigure.condition.SpringBootCondition
import org.springframework.context.annotation.ConditionContext
import org.springframework.core.type.AnnotatedTypeMetadata

/**
 * Matches when Boot's preferred JSON mapper is Jackson 3.
 *
 * Reads `spring.http.converters.preferred-json-mapper`, then
 * `spring.http.codecs.preferred-json-mapper`, defaulting to `jackson` when both are unset
 * (Boot's default).
 */
internal class OnPreferredJsonMapperJacksonCondition : SpringBootCondition() {
    override fun getMatchOutcome(context: ConditionContext, metadata: AnnotatedTypeMetadata): ConditionOutcome {
        val env = context.environment
        val preferred =
            env.getProperty(CONVERTERS_PROPERTY)
                ?: env.getProperty(CODECS_PROPERTY)
                ?: "jackson"
        val message = ConditionMessage.forCondition("Preferred JSON mapper")
        return if (preferred == "jackson") {
            ConditionOutcome.match(message.because("is '$preferred'"))
        } else {
            ConditionOutcome.noMatch(message.because("is '$preferred' (want jackson)"))
        }
    }

    companion object {
        const val CONVERTERS_PROPERTY = "spring.http.converters.preferred-json-mapper"
        const val CODECS_PROPERTY = "spring.http.codecs.preferred-json-mapper"
    }
}
