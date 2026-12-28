package br.com.comercio.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.comercio.R
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.common.IconActionButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComercioTopBar(
    @StringRes currentLabel: Int,
    isDashboard: Boolean,
    isEstablishment: Boolean,
    isRecurring: Boolean,
    isNewRecurring: Boolean,
    establishmentName: String?,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecurring: () -> Unit = {}
) {
    Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        CenterAlignedTopAppBar(
            title = {
                if (isDashboard) {
                    Text(
                        establishmentName?.takeIf { it.isNotBlank() } ?: "Fluxo de Caixa",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = when {
                            currentLabel == R.string.nav_add -> stringResource(R.string.top_new_transaction)
                            isNewRecurring -> stringResource(R.string.top_new_recurring)
                            else -> stringResource(currentLabel)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            navigationIcon = {
                when {
                    isDashboard -> IconActionButton(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Configurações",
                        onClick = onOpenSettings,
                        tint = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surface,
                        visualSize = 40.dp,
                        iconSize = 19.dp,
                        touchTargetSize = 48.dp,
                        showBorder = true,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )

                    isEstablishment || isRecurring -> IconActionButton(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        onClick = onNavigateBack,
                        tint = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surface,
                        visualSize = 40.dp,
                        iconSize = 19.dp,
                        touchTargetSize = 48.dp,
                        showBorder = true,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            },
            actions = {
                if (isDashboard) {
                    IconActionButton(
                        imageVector = Icons.Filled.Autorenew,
                        contentDescription = "Recorrências",
                        onClick = onOpenRecurring,
                        tint = MaterialTheme.colorScheme.onSurface,
                        containerColor = MaterialTheme.colorScheme.surface,
                        visualSize = 40.dp,
                        iconSize = 19.dp,
                        touchTargetSize = 48.dp,
                        showBorder = true,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground
            )
        )
        HorizontalDivider(
            color = MaterialTheme.comercioColors.cardBorder,
            thickness = 1.dp
        )
    }
}
