package br.com.comercio.presentation.ui.features.recurring.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Work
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
        ServicePreset("Salário", "Salário", Icons.Outlined.Work, Color(0xFF15803D), TransactionType.INCOME),
        ServicePreset("Pró-labore", "Pró-labore", Icons.Outlined.BusinessCenter, Color(0xFF166534), TransactionType.INCOME),
        ServicePreset("Aposentadoria", "Aposentadoria", Icons.Outlined.AccountBalance, Color(0xFF0F766E), TransactionType.INCOME),
        ServicePreset("Pensão", "Pensão", Icons.Outlined.AttachMoney, Color(0xFF047857), TransactionType.INCOME),
        ServicePreset("Comissão", "Comissão", Icons.Outlined.AttachMoney, Color(0xFF15803D), TransactionType.INCOME),
        ServicePreset("Aluguel recebido", "Aluguel", Icons.Outlined.HomeWork, Color(0xFF0E7490), TransactionType.INCOME),
        ServicePreset("Benefício", "Benefícios", Icons.Outlined.AccountBalance, Color(0xFF1D4ED8), TransactionType.INCOME)
    )

    val expenses = listOf(
        ServicePreset("Netflix", "Entretenimento", Icons.Outlined.Movie, Color(0xFFE50914)),
        ServicePreset("Spotify", "Entretenimento", Icons.Outlined.MusicNote, Color(0xFF1DB954)),
        ServicePreset("Disney+", "Entretenimento", Icons.Outlined.LiveTv, Color(0xFF113CCF)),
        ServicePreset("Amazon Prime", "Entretenimento", Icons.Outlined.ShoppingBag, Color(0xFF00A8E1)),
        ServicePreset("HBO Max", "Entretenimento", Icons.Outlined.Theaters, Color(0xFF7A0BCC)),
        ServicePreset("YouTube Premium", "Entretenimento", Icons.Outlined.PlayCircle, Color(0xFFFF0000)),
        ServicePreset("iCloud", "Armazenamento", Icons.Outlined.Cloud, Color(0xFF3693F3)),
        ServicePreset("Google One", "Armazenamento", Icons.Outlined.CloudUpload, Color(0xFF4285F4)),
        ServicePreset("Academia", "Saúde", Icons.Outlined.FitnessCenter, Color(0xFF16A34A)),
        ServicePreset("Xbox Game Pass", "Games", Icons.Outlined.SportsEsports, Color(0xFF107C10)),
        ServicePreset("PlayStation Plus", "Games", Icons.Outlined.SportsEsports, Color(0xFF003791)),
        ServicePreset("Duolingo", "Educação", Icons.Outlined.School, Color(0xFF58CC02)),
    )

    val list = income + expenses
}
