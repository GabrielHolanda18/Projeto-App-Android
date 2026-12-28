package br.com.comercio.domain.ocr

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

data class ParsedReceipt(
    val amount: BigDecimal? = null,
    val amountCents: Long? = null,
    val dateMillis: Long? = null,
    val description: String? = null,
    val suggestedCategory: String? = null
) {
    val hasAnyData: Boolean
        get() = amount != null || !description.isNullOrBlank() || !suggestedCategory.isNullOrBlank()
}

object ReceiptParser {

    internal const val MAX_RAW_TEXT_LENGTH = 20_000
    private val MAX_AMOUNT = BigDecimal("999999999999.99")
    private const val MAX_DESCRIPTION_LENGTH = 80

    private val DECIMAL_MONEY_REGEX = Regex(
        """(?<![\d.,/:-])(?:R\$\s*)?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2}|\d{1,3}(?:,\d{3})*\.\d{2}|\d+\.\d{2})(?![\d.,])""",
        RegexOption.IGNORE_CASE
    )

    private val CURRENCY_ONLY_MONEY_REGEX = Regex(
        """R\$\s*(\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2}|\d{1,3}(?:,\d{3})*\.\d{2}|\d+\.\d{2}|\d{1,3}(?:\.\d{3})+|\d+)(?![\d.,])""",
        RegexOption.IGNORE_CASE
    )

    private val NUMERIC_DATE_REGEX = Regex(
        """(?<!\d)(\d{1,2})[/-](\d{1,2})[/-](\d{2,4})(?!\d)(?:[\sT,\-]+(\d{1,2}):(\d{2})(?::\d{2})?)?"""
    )

    private val TEXT_MONTH_DATE_REGEX = Regex(
        """(?<!\d)(\d{1,2})(?:\s+DE\s+|[\s/-]+)(JAN(?:EIRO)?|FEV(?:EREIRO)?|MAR(?:CO)?|ABR(?:IL)?|MAI(?:O)?|JUN(?:HO)?|JUL(?:HO)?|AGO(?:STO)?|SET(?:EMBRO)?|OUT(?:UBRO)?|NOV(?:EMBRO)?|DEZ(?:EMBRO)?)(?:\s+DE\s+|[\s/-]+)(\d{2,4})(?!\d)(?:[\s,\-]+(\d{1,2}):(\d{2})(?::\d{2})?)?"""
    )

    private val TIER_1_AMOUNT_LABELS = listOf(
        "TOTAL A PAGAR",
        "VALOR A PAGAR",
        "TOTAL LIQUIDO",
        "VALOR TRANSFERIDO",
        "VALOR DO PIX",
        "VALOR PIX",
        "VALOR DA TRANSFERENCIA",
        "VALOR DO PAGAMENTO",
        "VALOR COBRADO"
    )

    private val TIER_2_AMOUNT_LABELS = listOf(
        "VALOR TOTAL",
        "TOTAL GERAL",
        "TOTAL DA NOTA",
        "TOTAL NOTA",
        "TOTAL DO CUPOM",
        "TOTAL CUPOM",
        "TOTAL DA COMPRA",
        "VALOR DA COMPRA",
        "TOTAL COMPRA"
    )

    private val TIER_3_AMOUNT_LABELS = listOf(
        "VALOR PAGO",
        "TOTAL PAGO"
    )

    private val TIER_4_AMOUNT_REGEX = Regex("""\b(TOTAL|VALOR)\b""")

    private val EXCLUDED_AMOUNT_KEYWORDS = listOf(
        "TROCO",
        "DESCONTO",
        "ACRESCIMO",
        "TRIBUTO",
        "IMPOSTO",
        "APROX",
        "UNITARIO",
        "VL UNIT",
        "VALOR UNIT",
        "QTD",
        "QUANTIDADE",
        "ITENS"
    )

    private val EXCLUDED_FALLBACK_KEYWORDS = EXCLUDED_AMOUNT_KEYWORDS + listOf(
        "CNPJ",
        "CPF",
        "CEP",
        "TELEFONE",
        "FONE",
        "TEL",
        "CHAVE",
        "PROTOCOLO",
        "AUTENTICACAO",
        "CODIGO"
    )

    private val RECIPIENT_LABELS = listOf(
        "ESTABELECIMENTO",
        "DESTINATARIO",
        "NOME DO RECEBEDOR",
        "RECEBEDOR",
        "BENEFICIARIO",
        "FAVORECIDO",
        "PAGO PARA",
        "ENVIADO PARA",
        "RAZAO SOCIAL",
        "NOME FANTASIA",
        "PARA"
    )

    private val RECIPIENT_SECTION_HEADERS = listOf(
        "DESTINO",
        "DESTINATARIO",
        "RECEBEDOR",
        "BENEFICIARIO",
        "FAVORECIDO",
        "DADOS DO RECEBEDOR",
        "QUEM RECEBEU"
    )

    private val IGNORED_HEADER_CONTAINS = listOf(
        "DANFE",
        "NFC-E",
        "NFCE",
        "NF-E",
        "CUPOM FISCAL",
        "DOCUMENTO AUXILIAR",
        "EXTRATO",
        "COMPROVANTE",
        "NOTA FISCAL",
        "VIA DO CLIENTE",
        "VIA CLIENTE",
        "SEM VALOR FISCAL",
        "NAO E DOCUMENTO FISCAL",
        "CHAVE DE ACESSO",
        "CONSULTE PELA CHAVE",
        "CNPJ",
        "CPF",
        "HTTP",
        "WWW.",
        "PIX ENVIADO",
        "PIX RECEBIDO",
        "TRANSFERENCIA REALIZADA",
        "TRANSFERENCIA PIX",
        "PAGAMENTO REALIZADO",
        "TRANSACAO APROVADA",
        "COMPRA APROVADA",
        "CARTAO DE CREDITO",
        "CARTAO DE DEBITO"
    )

    private val IGNORED_EXACT_LINES = setOf(
        "VALOR",
        "TOTAL",
        "SUBTOTAL",
        "DATA",
        "HORA",
        "RECIBO",
        "DESTINO",
        "ORIGEM",
        "INSTITUICAO",
        "BANCO",
        "AGENCIA",
        "CONTA",
        "TIPO DE CONTA",
        "PIX",
        "CREDITO",
        "DEBITO",
        "DINHEIRO",
        "APROVADO",
        "APROVADA",
        "DETALHES",
        "RESUMO"
    )

    private val IGNORED_HEADER_PREFIXES = listOf(
        "RUA ",
        "R. ",
        "AV ",
        "AV. ",
        "AVENIDA ",
        "RODOVIA ",
        "ROD. ",
        "ALAMEDA ",
        "PRACA ",
        "TRAVESSA ",
        "ENDERECO",
        "END.",
        "END:",
        "CEP",
        "IE:",
        "IE ",
        "IM:",
        "IM ",
        "TEL:",
        "TEL ",
        "FONE",
        "DATA:",
        "DATA ",
        "HORA:",
        "HORA ",
        "VALOR:",
        "VALOR ",
        "TOTAL:",
        "TOTAL A PAGAR",
        "TOTAL R$",
        "SUBTOTAL",
        "INSTITUICAO:",
        "BANCO ",
        "AGENCIA:",
        "CONTA:",
        "ID DA TRANSACAO",
        "AUTENTICACAO"
    )

    private data class CategoryRule(
        val category: String,
        val pattern: Regex
    )

    private val CATEGORY_RULES = listOf(
        CategoryRule(
            category = "Mercado",
            pattern = wordRegex(
                "supermercado", "hipermercado", "atacadao", "atacarejo", "assai",
                "carrefour", "pao de acucar", "mercadinho", "minimercado", "mercado",
                "hortifruti", "sacolao", "acougue", "mercearia", "emporio"
            )
        ),
        CategoryRule(
            category = "Alimentação",
            pattern = wordRegex(
                "restaurante", "lanchonete", "padaria", "panificadora", "confeitaria",
                "cafeteria", "cafe", "pizzaria", "hamburgueria", "churrascaria",
                "sorveteria", "ifood", "rappi", "mcdonald", "burger king", "subway",
                "starbucks", "sushi", "bistro", "boteco", "bar", "doceria",
                "refeicao", "almoco", "jantar", "marmita"
            )
        ),
        CategoryRule(
            category = "Transporte",
            pattern = wordRegex(
                "posto", "combustivel", "gasolina", "etanol", "diesel", "abastecimento",
                "ipiranga", "shell", "petrobras", "br mania", "uber", "99app", "99 pop",
                "taxi", "estacionamento", "pedagio", "sem parar", "veloe", "metro",
                "onibus", "bilhete unico", "oficina", "mecanica", "borracharia", "auto pecas"
            )
        ),
        CategoryRule(
            category = "Saúde",
            pattern = wordRegex(
                "farmacia", "drogaria", "drogasil", "droga raia", "pague menos",
                "panvel", "ultrafarma", "drogarias pacheco", "hospital", "clinica",
                "laboratorio", "exame", "dentista", "odonto", "medico", "consulta",
                "academia", "smart fit", "bluefit", "unimed", "amil", "sulamerica"
            )
        ),
        CategoryRule(
            category = "Contas",
            pattern = wordRegex(
                "energia", "eletrica", "enel", "cpfl", "cemig", "light", "copel",
                "celesc", "equatorial", "neoenergia", "sabesp", "sanepar", "copasa",
                "cedae", "agua", "esgoto", "comgas", "gas natural", "internet",
                "fibra", "vivo", "claro", "tim", "telefonia", "celular", "fatura",
                "conta de luz", "conta de agua"
            )
        ),
        CategoryRule(
            category = "Moradia",
            pattern = wordRegex(
                "aluguel", "condominio", "imobiliaria", "iptu", "leroy merlin",
                "telhanorte", "construcao", "ferragens", "marcenaria", "moveis", "colchao"
            )
        ),
        CategoryRule(
            category = "Educação",
            pattern = wordRegex(
                "escola", "colegio", "faculdade", "universidade", "curso",
                "mensalidade escolar", "livraria", "papelaria", "saraiva", "kalunga",
                "udemy", "alura", "duolingo"
            )
        ),
        CategoryRule(
            category = "Entretenimento",
            pattern = wordRegex(
                "cinema", "cinemark", "kinoplex", "teatro", "ingresso", "netflix",
                "spotify", "disney", "hbo", "prime video", "youtube", "steam",
                "playstation", "xbox", "nintendo", "boliche"
            )
        ),
        CategoryRule(
            category = "Compras",
            pattern = wordRegex(
                "magazine luiza", "magalu", "americanas", "casas bahia", "mercado livre",
                "shopee", "amazon", "shein", "renner", "riachuelo", "zara",
                "centauro", "netshoes", "decathlon", "shopping", "vestuario",
                "calcados", "eletronicos", "perfumaria", "boticario", "natura", "sephora"
            )
        )
    )

    fun parse(rawText: String): ParsedReceipt {
        if (rawText.isBlank()) return ParsedReceipt()

        val boundedText = if (rawText.length > MAX_RAW_TEXT_LENGTH) {
            rawText.take(MAX_RAW_TEXT_LENGTH)
        } else {
            rawText
        }

        val lines = boundedText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        if (lines.isEmpty()) return ParsedReceipt()

        val amount = extractTotalAmount(lines)
        val amountCents = amount?.movePointRight(2)?.longValueExact()
        val dateMillis = extractDateMillis(lines)
        val description = extractDescription(lines)
        val suggestedCategory = inferCategory(description, boundedText)

        return ParsedReceipt(
            amount = amount,
            amountCents = amountCents,
            dateMillis = dateMillis,
            description = description,
            suggestedCategory = suggestedCategory
        )
    }

    private fun extractTotalAmount(lines: List<String>): BigDecimal? {
        val normalizedLines = lines.map(::normalizeUpper)

        findAmountForLabels(lines, normalizedLines, TIER_1_AMOUNT_LABELS)?.let { return it }
        findAmountForLabels(lines, normalizedLines, TIER_2_AMOUNT_LABELS)?.let { return it }
        findAmountForLabels(lines, normalizedLines, TIER_3_AMOUNT_LABELS)?.let { return it }

        findAmountForPredicate(lines, normalizedLines) { normalized ->
            !normalized.contains("SUBTOTAL") &&
                !containsAny(normalized, EXCLUDED_AMOUNT_KEYWORDS) &&
                TIER_4_AMOUNT_REGEX.containsMatchIn(normalized)
        }?.let { return it }

        findAmountForPredicate(lines, normalizedLines) { normalized ->
            normalized.contains("SUBTOTAL") && !containsAny(normalized, EXCLUDED_AMOUNT_KEYWORDS)
        }?.let { return it }

        val currencyTaggedCandidates = lines.indices.flatMap { index ->
            val normalized = normalizedLines[index]
            if (containsAny(normalized, EXCLUDED_FALLBACK_KEYWORDS)) {
                emptyList()
            } else {
                extractCurrencyTaggedAmounts(lines[index])
            }
        }
        currencyTaggedCandidates.maxOrNull()?.let { return it }

        val fallbackCandidates = lines.indices.flatMap { index ->
            val normalized = normalizedLines[index]
            if (containsAny(normalized, EXCLUDED_FALLBACK_KEYWORDS)) {
                emptyList()
            } else {
                extractDecimalAmounts(lines[index])
            }
        }
        return fallbackCandidates.maxOrNull()
    }

    private fun findAmountForLabels(
        lines: List<String>,
        normalizedLines: List<String>,
        labels: List<String>
    ): BigDecimal? {
        return findAmountForPredicate(lines, normalizedLines) { normalized ->
            !containsAny(normalized, EXCLUDED_AMOUNT_KEYWORDS) &&
                labels.any { label -> normalized.contains(label) }
        }
    }

    private fun findAmountForPredicate(
        lines: List<String>,
        normalizedLines: List<String>,
        predicate: (String) -> Boolean
    ): BigDecimal? {
        var matchedAmount: BigDecimal? = null
        for (i in lines.indices) {
            if (!predicate(normalizedLines[i])) continue

            val sameLineAmounts = extractAmountsForLabeledLine(lines[i])
            if (sameLineAmounts.isNotEmpty()) {
                matchedAmount = sameLineAmounts.last()
                continue
            }

            val nextAmount = findAmountOnImmediateNextLines(lines, normalizedLines, i)
            if (nextAmount != null) {
                matchedAmount = nextAmount
            }
        }
        return matchedAmount
    }

    private fun findAmountOnImmediateNextLines(
        lines: List<String>,
        normalizedLines: List<String>,
        labelIndex: Int
    ): BigDecimal? {
        val nextIndex = labelIndex + 1
        if (nextIndex >= lines.size) return null

        val nextNormalized = normalizedLines[nextIndex]
        if (containsAny(nextNormalized, EXCLUDED_AMOUNT_KEYWORDS) || nextNormalized.contains("SUBTOTAL")) {
            return null
        }

        val nextAmounts = extractAmountsForLabeledLine(lines[nextIndex])
        if (nextAmounts.isNotEmpty()) {
            return nextAmounts.last()
        }

        if (nextNormalized == "R$" && nextIndex + 1 < lines.size) {
            val followingNormalized = normalizedLines[nextIndex + 1]
            if (!containsAny(followingNormalized, EXCLUDED_AMOUNT_KEYWORDS)) {
                return extractAmountsForLabeledLine("R$ ${lines[nextIndex + 1]}").lastOrNull()
            }
        }

        return null
    }

    private fun extractAmountsForLabeledLine(line: String): List<BigDecimal> {
        val decimalMatches = extractDecimalAmounts(line)
        if (decimalMatches.isNotEmpty()) return decimalMatches
        return extractCurrencyTaggedAmounts(line)
    }

    private fun extractDecimalAmounts(line: String): List<BigDecimal> =
        DECIMAL_MONEY_REGEX.findAll(line)
            .mapNotNull { parseMonetaryToken(it.groupValues[1]) }
            .toList()

    private fun extractCurrencyTaggedAmounts(line: String): List<BigDecimal> =
        CURRENCY_ONLY_MONEY_REGEX.findAll(line)
            .mapNotNull { parseMonetaryToken(it.groupValues[1]) }
            .toList()

    private fun parseMonetaryToken(token: String): BigDecimal? {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) return null

        val normalized = when {
            cleaned.contains(',') && cleaned.contains('.') -> {
                val lastComma = cleaned.lastIndexOf(',')
                val lastDot = cleaned.lastIndexOf('.')
                if (lastComma > lastDot) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(',') -> cleaned.replace(',', '.')
            cleaned.contains('.') -> {
                val afterLastDot = cleaned.substringAfterLast('.')
                if (afterLastDot.length == 2) {
                    cleaned
                } else {
                    cleaned.replace(".", "")
                }
            }
            else -> cleaned
        }

        return runCatching {
            val value = normalized.toBigDecimal().setScale(2, RoundingMode.UNNECESSARY)
            if (value <= BigDecimal.ZERO || value > MAX_AMOUNT) {
                null
            } else {
                value.movePointRight(2).longValueExact()
                value
            }
        }.getOrNull()
    }

    private fun extractDateMillis(lines: List<String>): Long? {
        for (line in lines) {
            NUMERIC_DATE_REGEX.find(line)?.let { match ->
                val day = match.groupValues[1].toIntOrNull()
                val month = match.groupValues[2].toIntOrNull()
                val yearRaw = match.groupValues[3].toIntOrNull()
                val hour = match.groupValues[4].toIntOrNull()
                val minute = match.groupValues[5].toIntOrNull()
                if (day != null && month != null && yearRaw != null) {
                    buildDateMillis(day, month, yearRaw, hour, minute)?.let { return it }
                }
            }

            val normalized = normalizeUpper(line)
            TEXT_MONTH_DATE_REGEX.find(normalized)?.let { match ->
                val day = match.groupValues[1].toIntOrNull()
                val month = parsePortugueseMonth(match.groupValues[2])
                val yearRaw = match.groupValues[3].toIntOrNull()
                val hour = match.groupValues[4].toIntOrNull()
                val minute = match.groupValues[5].toIntOrNull()
                if (day != null && month != null && yearRaw != null) {
                    buildDateMillis(day, month, yearRaw, hour, minute)?.let { return it }
                }
            }
        }
        return null
    }

    private fun parsePortugueseMonth(token: String): Int? = when {
        token.startsWith("JAN") -> 1
        token.startsWith("FEV") -> 2
        token.startsWith("MAR") -> 3
        token.startsWith("ABR") -> 4
        token.startsWith("MAI") -> 5
        token.startsWith("JUN") -> 6
        token.startsWith("JUL") -> 7
        token.startsWith("AGO") -> 8
        token.startsWith("SET") -> 9
        token.startsWith("OUT") -> 10
        token.startsWith("NOV") -> 11
        token.startsWith("DEZ") -> 12
        else -> null
    }

    private fun buildDateMillis(
        day: Int,
        month: Int,
        yearRaw: Int,
        hour: Int?,
        minute: Int?
    ): Long? {
        val year = if (yearRaw < 100) 2000 + yearRaw else yearRaw
        if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) return null
        if (hour != null && hour !in 0..23) return null
        if (minute != null && minute !in 0..59) return null

        return runCatching {
            Calendar.getInstance().apply {
                isLenient = false
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour ?: 0)
                set(Calendar.MINUTE, minute ?: 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.getOrNull()
    }

    private fun extractDescription(lines: List<String>): String? {
        val normalizedLines = lines.map(::normalizeUpper)

        for (i in lines.indices) {
            val line = lines[i]
            val normalized = normalizedLines[i]

            val matchedLabel = RECIPIENT_LABELS.firstOrNull { label ->
                normalized == label ||
                    normalized.startsWith("$label:") ||
                    normalized.startsWith("$label -")
            }
            if (matchedLabel != null) {
                val inlineCandidate = extractValueAfterSeparator(line)
                if (inlineCandidate != null && isValidMerchantLine(inlineCandidate)) {
                    return cleanDescription(inlineCandidate)
                }
                val nextCandidate = lines.getOrNull(i + 1)
                if (nextCandidate != null) {
                    val nextNorm = normalizedLines[i + 1]
                    if (nextNorm == "NOME" || nextNorm == "NOME:") {
                        lines.getOrNull(i + 2)
                            ?.takeIf(::isValidMerchantLine)
                            ?.let { return cleanDescription(it) }
                    } else if (isValidMerchantLine(nextCandidate)) {
                        return cleanDescription(nextCandidate)
                    }
                }
            }

            if ((normalized == "NOME" || normalized.startsWith("NOME:")) &&
                isWithinRecipientSection(normalizedLines, i)
            ) {
                val inlineCandidate = extractValueAfterSeparator(line)
                if (inlineCandidate != null && isValidMerchantLine(inlineCandidate)) {
                    return cleanDescription(inlineCandidate)
                }
                lines.getOrNull(i + 1)
                    ?.takeIf(::isValidMerchantLine)
                    ?.let { return cleanDescription(it) }
            }
        }

        val headerWindow = lines.take(10)
        for (candidate in headerWindow) {
            if (isValidMerchantLine(candidate)) {
                return cleanDescription(candidate)
            }
        }

        return null
    }

    private fun isWithinRecipientSection(normalizedLines: List<String>, index: Int): Boolean {
        val start = maxOf(0, index - 3)
        for (j in start until index) {
            if (RECIPIENT_SECTION_HEADERS.any { normalizedLines[j].contains(it) }) {
                return true
            }
        }
        return false
    }

    private fun extractValueAfterSeparator(line: String): String? {
        val colonIndex = line.indexOf(':')
        if (colonIndex != -1 && colonIndex < line.lastIndex) {
            return line.substring(colonIndex + 1).trim().takeIf { it.isNotEmpty() }
        }
        val dashIndex = line.indexOf(" - ")
        if (dashIndex != -1 && dashIndex + 3 < line.length) {
            return line.substring(dashIndex + 3).trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    private fun isValidMerchantLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.length < 3) return false

        val lettersCount = trimmed.count { it.isLetter() }
        if (lettersCount < 3) return false

        val digitsCount = trimmed.count { it.isDigit() }
        if (digitsCount > lettersCount) return false

        if (trimmed.contains("R$", ignoreCase = true)) return false
        if (NUMERIC_DATE_REGEX.containsMatchIn(trimmed)) return false
        if (DECIMAL_MONEY_REGEX.containsMatchIn(trimmed)) return false

        val normalized = normalizeUpper(trimmed)
        if (normalized in IGNORED_EXACT_LINES) return false
        if (IGNORED_HEADER_CONTAINS.any { normalized.contains(it) }) return false
        if (IGNORED_HEADER_PREFIXES.any { normalized.startsWith(it) }) return false

        return true
    }

    private fun cleanDescription(value: String): String =
        value
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '.', '*', '_', '|', '/')
            .take(MAX_DESCRIPTION_LENGTH)

    private fun inferCategory(description: String?, fullText: String): String? {
        if (!description.isNullOrBlank()) {
            matchCategory(normalizeLower(description))?.let { return it }
        }
        return matchCategory(normalizeLower(fullText))
    }

    private fun matchCategory(normalizedText: String): String? =
        CATEGORY_RULES.firstOrNull { rule -> rule.pattern.containsMatchIn(normalizedText) }?.category

    private fun wordRegex(vararg terms: String): Regex =
        Regex(
            terms.joinToString(prefix = """\b(?:""", separator = "|", postfix = """)\b""") {
                Regex.escape(it)
            }
        )

    private fun containsAny(text: String, keywords: List<String>): Boolean =
        keywords.any { text.contains(it) }

    private fun normalizeUpper(text: String): String =
        stripAccents(text).uppercase(Locale.ROOT)

    private fun normalizeLower(text: String): String =
        stripAccents(text).lowercase(Locale.ROOT)

    private fun stripAccents(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return buildString(decomposed.length) {
            for (ch in decomposed) {
                if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                    append(ch)
                }
            }
        }
    }
}
