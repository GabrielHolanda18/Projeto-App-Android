package br.com.comercio.data.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import br.com.comercio.data.model.TransactionType
import java.io.OutputStream
import java.util.TimeZone

class PdfReportService {

    fun writeReport(
        report: MonthlyReportData,
        outputStream: OutputStream,
        timeZone: TimeZone = TimeZone.getDefault()
    ) {
        val document = PdfDocument()
        val paints = ReportPaints()
        var currentPage: PdfDocument.Page? = null
        var pageNumber = 0

        fun finishCurrentPage(canvas: Canvas) {
            drawFooter(canvas, pageNumber, paints)
            currentPage?.let { page ->
                document.finishPage(page)
                currentPage = null
            }
        }

        fun startNewPage(): Canvas {
            pageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            return page.canvas
        }

        try {
            var canvas = startNewPage()
            var y = drawMainHeader(canvas, report, timeZone, paints)

            y += SECTION_GAP
            y = drawFinancialSummary(canvas, y, report, paints)

            y += SECTION_GAP
            y = drawCategoryBreakdown(canvas, y, report, paints)

            y += SECTION_GAP
            val minSpaceForTransactionsStart = SECTION_TITLE_HEIGHT + TABLE_HEADER_HEIGHT +
                if (report.transactions.isEmpty()) EMPTY_BOX_HEIGHT else TABLE_ROW_HEIGHT
            if (y + minSpaceForTransactionsStart > CONTENT_BOTTOM) {
                finishCurrentPage(canvas)
                canvas = startNewPage()
                y = drawContinuationHeader(canvas, report, paints) + SECTION_GAP
            }

            y = drawSectionTitle(
                canvas = canvas,
                y = y,
                title = "Lançamentos do Período (${report.transactions.size})",
                paints = paints
            )

            if (report.transactions.isEmpty()) {
                drawEmptyTransactionsBox(canvas, y, report.periodLabel, paints)
            } else {
                y = drawTableHeader(canvas, y, paints)
                report.transactions.forEachIndexed { index, transaction ->
                    if (y + TABLE_ROW_HEIGHT > CONTENT_BOTTOM) {
                        finishCurrentPage(canvas)
                        canvas = startNewPage()
                        y = drawContinuationHeader(canvas, report, paints) + 16f
                        y = drawTableHeader(canvas, y, paints)
                    }
                    y = drawTransactionRow(canvas, y, transaction, index, paints)
                }
            }

            finishCurrentPage(canvas)
            document.writeTo(outputStream)
        } finally {
            currentPage?.let { page ->
                runCatching { document.finishPage(page) }
            }
            document.close()
        }
    }

    private fun drawMainHeader(
        canvas: Canvas,
        report: MonthlyReportData,
        timeZone: TimeZone,
        paints: ReportPaints
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), MAIN_HEADER_HEIGHT, paints.headerBackground)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), ACCENT_BAR_HEIGHT, paints.accentBar)

        val leftMaxWidth = CONTENT_WIDTH * 0.56f
        canvas.drawText(
            "Relatório Mensal",
            MARGIN_HORIZONTAL,
            40f,
            paints.headerTitle
        )
        canvas.drawText(
            ellipsize(report.establishmentName, paints.headerSubtitle, leftMaxWidth),
            MARGIN_HORIZONTAL,
            62f,
            paints.headerSubtitle
        )

        val rightX = PAGE_WIDTH - MARGIN_HORIZONTAL
        canvas.drawText(
            report.periodLabel,
            rightX,
            40f,
            paints.headerPeriodRight
        )
        canvas.drawText(
            "Gerado em ${PdfReportFormatter.formatGeneratedAt(report.generatedAtMillis, timeZone)}",
            rightX,
            60f,
            paints.headerMetaRight
        )

        return MAIN_HEADER_HEIGHT
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        report: MonthlyReportData,
        paints: ReportPaints
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), CONTINUATION_HEADER_HEIGHT, paints.headerBackground)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), ACCENT_BAR_HEIGHT, paints.accentBar)

        val leftMaxWidth = CONTENT_WIDTH * 0.55f
        canvas.drawText(
            ellipsize(report.establishmentName, paints.continuationTitle, leftMaxWidth),
            MARGIN_HORIZONTAL,
            27f,
            paints.continuationTitle
        )
        canvas.drawText(
            "Relatório Mensal • ${report.periodLabel}",
            PAGE_WIDTH - MARGIN_HORIZONTAL,
            27f,
            paints.continuationMetaRight
        )

        return CONTINUATION_HEADER_HEIGHT
    }

    private fun drawFinancialSummary(
        canvas: Canvas,
        startY: Float,
        report: MonthlyReportData,
        paints: ReportPaints
    ): Float {
        var y = drawSectionTitle(canvas, startY, "Resumo Financeiro", paints)
        val cardGap = 12f
        val cardWidth = (CONTENT_WIDTH - cardGap * 2f) / 3f
        val cardHeight = 64f

        val balancePaint = if (report.netBalance.signum() >= 0) {
            paints.summaryValueIncome
        } else {
            paints.summaryValueExpense
        }

        drawSummaryCard(
            canvas = canvas,
            left = MARGIN_HORIZONTAL,
            top = y,
            width = cardWidth,
            height = cardHeight,
            label = "Entradas",
            value = PdfReportFormatter.formatCurrency(report.totalIncome),
            valuePaint = paints.summaryValueIncome,
            paints = paints
        )
        drawSummaryCard(
            canvas = canvas,
            left = MARGIN_HORIZONTAL + cardWidth + cardGap,
            top = y,
            width = cardWidth,
            height = cardHeight,
            label = "Saídas",
            value = PdfReportFormatter.formatCurrency(report.totalExpense),
            valuePaint = paints.summaryValueExpense,
            paints = paints
        )
        drawSummaryCard(
            canvas = canvas,
            left = MARGIN_HORIZONTAL + (cardWidth + cardGap) * 2f,
            top = y,
            width = cardWidth,
            height = cardHeight,
            label = "Saldo Líquido",
            value = PdfReportFormatter.formatCurrency(report.netBalance),
            valuePaint = balancePaint,
            paints = paints
        )

        y += cardHeight
        return y
    }

    private fun drawSummaryCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        label: String,
        value: String,
        valuePaint: Paint,
        paints: ReportPaints
    ) {
        val rect = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(rect, 8f, 8f, paints.cardFill)
        canvas.drawRoundRect(rect, 8f, 8f, paints.cardStroke)

        val innerX = left + 12f
        val innerMaxWidth = width - 24f
        canvas.drawText(label, innerX, top + 22f, paints.summaryLabel)
        drawFittedText(
            canvas = canvas,
            text = value,
            x = innerX,
            y = top + 46f,
            maxWidth = innerMaxWidth,
            basePaint = valuePaint
        )
    }

    private fun drawCategoryBreakdown(
        canvas: Canvas,
        startY: Float,
        report: MonthlyReportData,
        paints: ReportPaints
    ): Float {
        var y = drawSectionTitle(canvas, startY, "Principais Categorias de Despesas", paints)
        val categories = report.topExpenseCategories

        if (categories.isEmpty()) {
            val rect = RectF(MARGIN_HORIZONTAL, y, PAGE_WIDTH - MARGIN_HORIZONTAL, y + 36f)
            canvas.drawRoundRect(rect, 8f, 8f, paints.cardFill)
            canvas.drawRoundRect(rect, 8f, 8f, paints.cardStroke)
            canvas.drawText(
                "Nenhuma despesa registrada neste período.",
                MARGIN_HORIZONTAL + 12f,
                y + 22f,
                paints.mutedText
            )
            return y + 36f
        }

        val containerPadding = 12f
        val itemHeight = 28f
        val containerHeight = containerPadding * 2f + categories.size * itemHeight - 4f
        val rect = RectF(MARGIN_HORIZONTAL, y, PAGE_WIDTH - MARGIN_HORIZONTAL, y + containerHeight)
        canvas.drawRoundRect(rect, 8f, 8f, paints.cardFill)
        canvas.drawRoundRect(rect, 8f, 8f, paints.cardStroke)

        var rowY = y + containerPadding
        val barLeft = MARGIN_HORIZONTAL + containerPadding
        val barRight = PAGE_WIDTH - MARGIN_HORIZONTAL - containerPadding
        val barMaxWidth = barRight - barLeft

        categories.forEach { item ->
            val valueText = "${PdfReportFormatter.formatCurrency(item.total)}  (${PdfReportFormatter.formatPercentage(item.percentage)})"
            val valueWidth = paints.categoryValueRight.measureText(valueText)
            val labelMaxWidth = (barMaxWidth - valueWidth - 12f).coerceAtLeast(60f)
            val countSuffix = if (item.transactionCount == 1) "1 lançamento" else "${item.transactionCount} lançamentos"
            val label = "${item.category} • $countSuffix"

            canvas.drawText(
                ellipsize(label, paints.categoryLabel, labelMaxWidth),
                barLeft,
                rowY + 11f,
                paints.categoryLabel
            )
            canvas.drawText(
                valueText,
                barRight,
                rowY + 11f,
                paints.categoryValueRight
            )

            val trackTop = rowY + 17f
            val trackRect = RectF(barLeft, trackTop, barRight, trackTop + 5f)
            canvas.drawRoundRect(trackRect, 2.5f, 2.5f, paints.progressTrack)

            val ratio = (item.percentage / 100.0).coerceIn(0.0, 1.0).toFloat()
            val fillWidth = (barMaxWidth * ratio).coerceAtLeast(if (ratio > 0f) 4f else 0f)
            if (fillWidth > 0f) {
                val fillRect = RectF(barLeft, trackTop, barLeft + fillWidth, trackTop + 5f)
                canvas.drawRoundRect(fillRect, 2.5f, 2.5f, paints.progressFill)
            }

            rowY += itemHeight
        }

        return y + containerHeight
    }

    private fun drawSectionTitle(
        canvas: Canvas,
        y: Float,
        title: String,
        paints: ReportPaints
    ): Float {
        canvas.drawText(title, MARGIN_HORIZONTAL, y + 13f, paints.sectionTitle)
        return y + SECTION_TITLE_HEIGHT
    }

    private fun drawEmptyTransactionsBox(
        canvas: Canvas,
        y: Float,
        periodLabel: String,
        paints: ReportPaints
    ) {
        val rect = RectF(MARGIN_HORIZONTAL, y, PAGE_WIDTH - MARGIN_HORIZONTAL, y + EMPTY_BOX_HEIGHT)
        canvas.drawRoundRect(rect, 8f, 8f, paints.cardFill)
        canvas.drawRoundRect(rect, 8f, 8f, paints.cardStroke)
        canvas.drawText(
            "Nenhum lançamento registrado em $periodLabel.",
            MARGIN_HORIZONTAL + 12f,
            y + 26f,
            paints.mutedText
        )
    }

    private fun drawTableHeader(
        canvas: Canvas,
        y: Float,
        paints: ReportPaints
    ): Float {
        val rect = RectF(MARGIN_HORIZONTAL, y, PAGE_WIDTH - MARGIN_HORIZONTAL, y + TABLE_HEADER_HEIGHT)
        canvas.drawRect(rect, paints.headerBackground)

        val baseline = y + 15.5f
        canvas.drawText("Data", COL_DATE_X, baseline, paints.tableHeader)
        canvas.drawText("Tipo", COL_TYPE_X, baseline, paints.tableHeader)
        canvas.drawText("Categoria", COL_CATEGORY_X, baseline, paints.tableHeader)
        canvas.drawText("Descrição", COL_DESCRIPTION_X, baseline, paints.tableHeader)
        canvas.drawText("Valor", COL_AMOUNT_RIGHT_X, baseline, paints.tableHeaderRight)

        return y + TABLE_HEADER_HEIGHT
    }

    private fun drawTransactionRow(
        canvas: Canvas,
        y: Float,
        transaction: MonthlyReportTransaction,
        index: Int,
        paints: ReportPaints
    ): Float {
        val rowBottom = y + TABLE_ROW_HEIGHT
        if (index % 2 == 1) {
            canvas.drawRect(MARGIN_HORIZONTAL, y, PAGE_WIDTH - MARGIN_HORIZONTAL, rowBottom, paints.zebraFill)
        }
        canvas.drawLine(MARGIN_HORIZONTAL, rowBottom, PAGE_WIDTH - MARGIN_HORIZONTAL, rowBottom, paints.dividerLine)

        val baseline = y + 14.5f
        val descriptionText = transaction.description.ifBlank { "-" }
        val isIncome = transaction.type == TransactionType.INCOME
        val amountPrefix = if (isIncome) "+ " else "- "
        val amountText = amountPrefix + PdfReportFormatter.formatCurrency(transaction.amount)
        val amountPaint = if (isIncome) paints.tableAmountIncomeRight else paints.tableAmountExpenseRight

        canvas.drawText(transaction.dateFormatted, COL_DATE_X, baseline, paints.tableCell)
        canvas.drawText(
            PdfReportFormatter.formatTransactionType(transaction.type),
            COL_TYPE_X,
            baseline,
            paints.tableCell
        )
        canvas.drawText(
            ellipsize(transaction.category, paints.tableCell, COL_CATEGORY_WIDTH),
            COL_CATEGORY_X,
            baseline,
            paints.tableCell
        )
        canvas.drawText(
            ellipsize(descriptionText, paints.tableCellMuted, COL_DESCRIPTION_WIDTH),
            COL_DESCRIPTION_X,
            baseline,
            paints.tableCellMuted
        )
        canvas.drawText(
            ellipsize(amountText, amountPaint, COL_AMOUNT_WIDTH),
            COL_AMOUNT_RIGHT_X,
            baseline,
            amountPaint
        )

        return rowBottom
    }

    private fun drawFooter(
        canvas: Canvas,
        pageNumber: Int,
        paints: ReportPaints
    ) {
        val lineY = PAGE_HEIGHT - 36f
        canvas.drawLine(MARGIN_HORIZONTAL, lineY, PAGE_WIDTH - MARGIN_HORIZONTAL, lineY, paints.dividerLine)
        canvas.drawText(
            "Documento gerado offline",
            MARGIN_HORIZONTAL,
            lineY + 16f,
            paints.footerText
        )
        canvas.drawText(
            "Página $pageNumber",
            PAGE_WIDTH - MARGIN_HORIZONTAL,
            lineY + 16f,
            paints.footerTextRight
        )
    }

    private fun drawFittedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        basePaint: Paint,
        minTextSize: Float = 9f
    ) {
        val paint = Paint(basePaint)
        while (paint.textSize > minTextSize && paint.measureText(text) > maxWidth) {
            paint.textSize -= 0.5f
        }
        canvas.drawText(ellipsize(text, paint, maxWidth), x, y, paint)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
        val ellipsis = "..."
        val ellipsisWidth = paint.measureText(ellipsis)
        val available = (maxWidth - ellipsisWidth).coerceAtLeast(0f)
        if (available <= 0f) return ellipsis
        val count = paint.breakText(text, true, available, null)
        return if (count <= 0) ellipsis else text.substring(0, count).trimEnd() + ellipsis
    }

    private class ReportPaints {
        private val regularTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        private val boldTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

        val headerBackground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_HEADER_MIDNIGHT
            style = Paint.Style.FILL
        }
        val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT_INDIGO
            style = Paint.Style.FILL
        }
        val headerTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 18f
            typeface = boldTypeface
        }
        val headerSubtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_HEADER_MUTED
            textSize = 11.5f
            typeface = regularTypeface
        }
        val headerPeriodRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 13f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val headerMetaRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_HEADER_MUTED
            textSize = 9f
            typeface = regularTypeface
            textAlign = Paint.Align.RIGHT
        }
        val continuationTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 11f
            typeface = boldTypeface
        }
        val continuationMetaRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_HEADER_MUTED
            textSize = 9.5f
            typeface = regularTypeface
            textAlign = Paint.Align.RIGHT
        }
        val sectionTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 12f
            typeface = boldTypeface
        }
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_SURFACE
            style = Paint.Style.FILL
        }
        val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val summaryLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 9.5f
            typeface = regularTypeface
        }
        val summaryValueIncome = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INCOME
            textSize = 14f
            typeface = boldTypeface
        }
        val summaryValueExpense = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EXPENSE
            textSize = 14f
            typeface = boldTypeface
        }
        val categoryLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 9.5f
            typeface = regularTypeface
        }
        val categoryValueRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 9.5f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val progressTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.FILL
        }
        val progressFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT_INDIGO
            style = Paint.Style.FILL
        }
        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 10f
            typeface = regularTypeface
        }
        val tableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 9f
            typeface = boldTypeface
        }
        val tableHeaderRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WHITE
            textSize = 9f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val tableCell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 8.8f
            typeface = regularTypeface
        }
        val tableCellMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 8.8f
            typeface = regularTypeface
        }
        val tableAmountIncomeRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INCOME
            textSize = 8.8f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val tableAmountExpenseRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EXPENSE
            textSize = 8.8f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val zebraFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ZEBRA_ROW
            style = Paint.Style.FILL
        }
        val dividerLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val footerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 8.5f
            typeface = regularTypeface
        }
        val footerTextRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 8.5f
            typeface = regularTypeface
            textAlign = Paint.Align.RIGHT
        }
    }

    companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842

        private const val MARGIN_HORIZONTAL = 36f
        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_HORIZONTAL * 2f
        private const val CONTENT_BOTTOM = PAGE_HEIGHT - 48f

        private const val ACCENT_BAR_HEIGHT = 4f
        private const val MAIN_HEADER_HEIGHT = 84f
        private const val CONTINUATION_HEADER_HEIGHT = 40f
        private const val SECTION_GAP = 18f
        private const val SECTION_TITLE_HEIGHT = 22f
        private const val EMPTY_BOX_HEIGHT = 42f
        private const val TABLE_HEADER_HEIGHT = 24f
        private const val TABLE_ROW_HEIGHT = 22f

        private const val COL_DATE_X = MARGIN_HORIZONTAL + 6f
        private const val COL_TYPE_X = MARGIN_HORIZONTAL + 68f
        private const val COL_CATEGORY_X = MARGIN_HORIZONTAL + 120f
        private const val COL_CATEGORY_WIDTH = 104f
        private const val COL_DESCRIPTION_X = MARGIN_HORIZONTAL + 232f
        private const val COL_DESCRIPTION_WIDTH = 182f
        private const val COL_AMOUNT_WIDTH = 98f
        private const val COL_AMOUNT_RIGHT_X = PAGE_WIDTH - MARGIN_HORIZONTAL - 6f

        private const val COLOR_HEADER_MIDNIGHT = 0xFF14183D.toInt()
        private const val COLOR_ACCENT_INDIGO = 0xFF5B4DF0.toInt()
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
        private const val COLOR_HEADER_MUTED = 0xFFC7D0F0.toInt()
        private const val COLOR_CARD_SURFACE = 0xFFF6F8FB.toInt()
        private const val COLOR_ZEBRA_ROW = 0xFFF8FAFC.toInt()
        private const val COLOR_BORDER = 0xFFE2E8F0.toInt()
        private const val COLOR_TEXT_PRIMARY = 0xFF0F172A.toInt()
        private const val COLOR_TEXT_SECONDARY = 0xFF64748B.toInt()
        private const val COLOR_INCOME = 0xFF15803D.toInt()
        private const val COLOR_EXPENSE = 0xFFBE123C.toInt()
    }
}
