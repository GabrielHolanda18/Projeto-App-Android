package br.com.comercio.data.export

object CsvSanitizer {

    fun escapeField(value: String): String {
        var out = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        if (out.isNotEmpty() && out[0] in "=+-@") {
            out = "'$out"
        }
        val needsQuoting = out.any { it == ',' || it == '"' } ||
            out.startsWith(" ") || out.endsWith(" ")
        return if (needsQuoting) "\"${out.replace("\"", "\"\"")}\"" else out
    }
}