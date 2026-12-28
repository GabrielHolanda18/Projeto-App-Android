package br.com.comercio.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    showBackButton: Boolean,
    isNewRecurring: Boolean,
    establishmentName: String?,
    privacyMode: Boolean = false,
    onTogglePrivacy: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val actionSurface = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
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
                    containerColor = actionSurface,
                    visualSize = 40.dp,
                    iconSize = 19.dp,
                    touchTargetSize = 48.dp,
                    showBorder = true,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )

                showBackButton -> IconActionButton(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    onClick = onNavigateBack,
                    tint = MaterialTheme.colorScheme.onSurface,
                    containerColor = actionSurface,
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
                    imageVector = if (privacyMode) {
                        Icons.Filled.VisibilityOff
                    } else {
                        Icons.Filled.Visibility
                    },
                    contentDescription = if (privacyMode) {
                        "Mostrar valores"
                    } else {
                        "Ocultar valores"
                    },
                    onClick = onTogglePrivacy,
                    tint = if (privacyMode) {
                        MaterialTheme.comercioColors.accentIndigo
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    containerColor = actionSurface,
                    visualSize = 40.dp,
                    iconSize = 19.dp,
                    touchTargetSize = 48.dp,
                    showBorder = true,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
            actionIconContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}
