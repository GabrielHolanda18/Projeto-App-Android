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

data class ServicePreset(
    val name: String,
    val category: String,
    val icon: ImageVector,
    val brandColor: Color
)

object ServicePresets {
    val list = listOf(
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
}
