package br.com.comercio.domain.recurring

object RecurringDescription {

    private const val AUTOMATIC_SUFFIX = " (recorrência automática)"

    fun generated(name: String): String = "${withoutAutomaticSuffix(name)}$AUTOMATIC_SUFFIX"

    fun withoutAutomaticSuffix(value: String): String {
        var normalized = value.trim()
        while (normalized.endsWith(AUTOMATIC_SUFFIX)) {
            normalized = normalized.removeSuffix(AUTOMATIC_SUFFIX).trimEnd()
        }
        return normalized
    }

    fun templateName(description: String, fallback: String): String =
        withoutAutomaticSuffix(description).ifBlank { fallback.trim() }
}
