package br.com.comercio.data.export

import br.com.comercio.data.model.TransactionEntity
import java.text.SimpleDateFormat
import java.io.StringWriter
import java.util.Date
import java.util.Locale

object CsvFormatter {

    private const val HEADER = "Tipo,Categoria,Descrição,Valor,Data\n"
    fun format(transactions: List<TransactionEntity>): String {
        val output = StringWriter()
        write(transactions, output)
        return output.toString()
    }

    fun write(transactions: Iterable<TransactionEntity>, output: Appendable) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        output.append(HEADER)
        transactions.forEach { transaction ->
            output
                .append(transaction.type.name).append(',')
                .append(CsvSanitizer.escapeField(transaction.category)).append(',')
                .append(CsvSanitizer.escapeField(transaction.description)).append(',')
                .append(CsvSanitizer.escapeField(transaction.amount.toPlainString())).append(',')
                .append(CsvSanitizer.escapeField(dateFormat.format(Date(transaction.timestamp))))
                .append('\n')
        }
    }
}
