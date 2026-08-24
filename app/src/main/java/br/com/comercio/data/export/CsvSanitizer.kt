package br.com.comercio.data.export

object CsvSanitizer {

    fun escapeField(value: String): String {
        var out = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val formulaStart = out.trimStart(' ', '\t', '\u000B', '\u000C')
        if (formulaStart.isNotEmpty() && formulaStart[0] in "=+-@") {
            out = "'$out"
        }
        val needsQuoting = out.any { it == ',' || it == '"' } ||
            out.startsWith(" ") || out.endsWith(" ") || out.contains('\t')
        return if (needsQuoting) "\"${out.replace("\"", "\"\"")}\"" else out
    }
}
