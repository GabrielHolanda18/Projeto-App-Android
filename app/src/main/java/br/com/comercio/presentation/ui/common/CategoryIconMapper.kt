package br.com.comercio.presentation.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalDining
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.ui.graphics.vector.ImageVector

fun categoryIconFor(category: String): ImageVector {
    val normalized = category.lowercase().trim()
    return when {
        normalized.contains("aliment") || normalized.contains("mercado") -> Icons.Filled.LocalDining
        normalized.contains("transporte") || normalized.contains("combust") || normalized.contains("uber") -> {
            Icons.Filled.DirectionsCar
        }
        normalized.contains("moradia") || normalized.contains("casa") || normalized.contains("aluguel") -> {
            Icons.Filled.Home
        }
        normalized.contains("entreten") || normalized.contains("stream") -> Icons.Filled.Movie
        normalized.contains("armazen") || normalized.contains("storage") || normalized.contains("cloud") -> {
            Icons.Outlined.Cloud
        }
        normalized.contains("conta") || normalized.contains("energia") || normalized.contains("luz") -> Icons.Filled.Bolt
        normalized.contains("compra") -> Icons.Filled.ShoppingCart
        else -> Icons.AutoMirrored.Filled.ReceiptLong
    }
}
