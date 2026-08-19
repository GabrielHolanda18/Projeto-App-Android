package br.com.comercio.data.export

import br.com.comercio.data.model.TransactionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvFormatter {

    private const val HEADER = "Tipo,Categoria,Descrição,Valor,Data\n"
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun format(transactions: List<TransactionEntity>): String {
        val builder = StringBuilder(HEADER)
        transactions.forEach { transaction ->
            builder
                .append(transaction.type.name).append(',')
                .append(CsvSanitizer.escapeField(transaction.category)).append(',')
                .append(CsvSanitizer.escapeField(transaction.description)).append(',')
                .append(CsvSanitizer.escapeField(transaction.amount.toPlainString())).append(',')
                .append(CsvSanitizer.escapeField(dateFormat.format(Date(transaction.timestamp))))
                .append('\n')
        }
        return builder.toString()
    }
}