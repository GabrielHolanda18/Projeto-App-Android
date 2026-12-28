package br.com.comercio.data.export

object CsvSanitizer {

    fun escapeField(value: String): String {
        var out = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val formulaStart = out.trimStart {
            it.isWhitespace() ||
                Character.isSpaceChar(it) ||
                Character.getType(it) == Character.FORMAT.toInt()
        }
        if (formulaStart.isNotEmpty() && formulaStart[0] in "=+-@") {
            out = "'$out"
        }
        val needsQuoting = out.any { it == ',' || it == '"' } ||
            out.startsWith(" ") || out.endsWith(" ") ||
            out.any { it == '\t' || it == '\u000B' || it == '\u000C' }
        return if (needsQuoting) "\"${out.replace("\"", "\"\"")}\"" else out
    }
}
