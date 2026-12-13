package io.github.awskotlin.model

/**
 * One user message attribute, matching the SDK `dataType` / `stringValue` / `binaryValue`
 * fields.
 *
 * SQS data types are `String`, `Number`, and `Binary`. SNS also uses `String.Array`, which
 * is still a [stringValue]. A `Number` is a [stringValue]. Not a data class: [binaryValue]
 * equality is content-based.
 */
class Header(val dataType: String, val stringValue: String? = null, val binaryValue: ByteArray? = null) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Header) return false
        return dataType == other.dataType &&
            stringValue == other.stringValue &&
            (binaryValue?.contentEquals(other.binaryValue) ?: (other.binaryValue == null))
    }

    override fun hashCode(): Int {
        var result = dataType.hashCode()
        result = 31 * result + (stringValue?.hashCode() ?: 0)
        result = 31 * result + (binaryValue?.contentHashCode() ?: 0)
        return result
    }

    override fun toString(): String =
        "Header(dataType=$dataType, stringValue=$stringValue, binaryValue=${binaryValue?.size ?: 0} bytes)"
}
