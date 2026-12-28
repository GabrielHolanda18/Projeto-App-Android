package br.com.comercio.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import br.com.comercio.R

const val ESTABLISHMENT_ROUTE = "establishment"
const val ADD_ROUTE = "add?editId={editId}&type={type}"
const val RECURRING_ROUTE = "recurring"
const val RECURRING_FORM_ROUTE = "recurring/new"
const val RECURRING_EDIT_ROUTE = "recurring/edit?editId={editId}"

enum class Destination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val showInBottomBar: Boolean
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Home, true),
    HISTORY("history", R.string.nav_history, Icons.AutoMirrored.Filled.ReceiptLong, true),
    METRICS("metrics", R.string.nav_metrics, Icons.Filled.BarChart, true),
    RECURRING(RECURRING_ROUTE, R.string.nav_recurring, Icons.Filled.Autorenew, true),
    ADD("add", R.string.nav_add, Icons.Filled.AddCircle, false),
    ESTABLISHMENT(ESTABLISHMENT_ROUTE, R.string.nav_establishment, Icons.Filled.Settings, false)
}
