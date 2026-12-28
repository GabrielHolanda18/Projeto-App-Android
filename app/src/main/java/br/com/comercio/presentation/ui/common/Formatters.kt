package br.com.comercio.presentation.ui.common

import java.math.BigDecimal
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val currencyFormat: NumberFormat =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))

private val dateTimeFormat: SimpleDateFormat =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

const val MASKED_CURRENCY_TEXT = "R$ ••••"

fun formatCurrency(value: BigDecimal): String = currencyFormat.format(value)

fun formatCurrency(value: BigDecimal, privacyMode: Boolean): String =
    if (privacyMode) MASKED_CURRENCY_TEXT else formatCurrency(value)

fun formatDateTime(epochMillis: Long): String = dateTimeFormat.format(Date(epochMillis))