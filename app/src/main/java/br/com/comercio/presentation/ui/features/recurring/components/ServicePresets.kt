package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Work
import br.com.comercio.data.model.TransactionType

data class ServicePreset(
    val name: String,
    val category: String,
    val icon: ImageVector,
    val brandColor: Color,
    val type: TransactionType = TransactionType.EXPENSE
)

object ServicePresets {
    val income = listOf(
        ServicePreset("Salário", "Salário", Icons.Filled.Work, Color(0xFF15803D), TransactionType.INCOME),
        ServicePreset("Pró-labore", "Pró-labore", Icons.Filled.BusinessCenter, Color(0xFF166534), TransactionType.INCOME),
        ServicePreset("Aposentadoria", "Aposentadoria", Icons.Filled.AccountBalance, Color(0xFF0F766E), TransactionType.INCOME),
        ServicePreset("Pensão", "Pensão", Icons.Filled.AttachMoney, Color(0xFF047857), TransactionType.INCOME),
        ServicePreset("Comissão", "Comissão", Icons.Filled.AttachMoney, Color(0xFF15803D), TransactionType.INCOME),
        ServicePreset("Aluguel recebido", "Aluguel", Icons.Filled.Home, Color(0xFF0E7490), TransactionType.INCOME),
        ServicePreset("Benefício", "Benefícios", Icons.Filled.AccountBalance, Color(0xFF1D4ED8), TransactionType.INCOME)
    )

    val expenses = listOf(
        ServicePreset("Netflix", "Entretenimento", Icons.Filled.Movie, Color(0xFFE50914)),
        ServicePreset("Spotify", "Entretenimento", Icons.Filled.MusicNote, Color(0xFF1DB954)),
        ServicePreset("Disney+", "Entretenimento", Icons.Filled.LiveTv, Color(0xFF113CCF)),
        ServicePreset("Amazon Prime", "Entretenimento", Icons.Filled.ShoppingCart, Color(0xFF00A8E1)),
        ServicePreset("HBO Max", "Entretenimento", Icons.Filled.Theaters, Color(0xFF7A0BCC)),
        ServicePreset("YouTube Premium", "Entretenimento", Icons.Filled.PlayArrow, Color(0xFFFF0000)),
        ServicePreset("iCloud", "Armazenamento", Icons.Filled.Cloud, Color(0xFF3693F3)),
        ServicePreset("Google One", "Armazenamento", Icons.Filled.CloudUpload, Color(0xFF4285F4)),
        ServicePreset("Academia", "Saúde", Icons.Filled.FitnessCenter, Color(0xFF16A34A)),
        ServicePreset("Xbox Game Pass", "Games", Icons.Filled.SportsEsports, Color(0xFF107C10)),
        ServicePreset("PlayStation Plus", "Games", Icons.Filled.SportsEsports, Color(0xFF003791)),
        ServicePreset("Duolingo", "Educação", Icons.Filled.School, Color(0xFF58CC02)),
    )

    val list = income + expenses
}
