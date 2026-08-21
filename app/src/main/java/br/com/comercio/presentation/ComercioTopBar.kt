package br.com.comercio.presentation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.HeaderBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComercioTopBar(
    @StringRes currentLabel: Int,
    isDashboard: Boolean,
    isEstablishment: Boolean,
    isRecurring: Boolean,
    establishmentName: String?,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRecurring: () -> Unit = {}
) {
    Column(modifier = Modifier.background(HeaderBackground)) {
        CenterAlignedTopAppBar(
            title = {
                if (isDashboard) {
                    Text(
                        establishmentName?.takeIf { it.isNotBlank() } ?: "Fluxo de Caixa",
                        style = MaterialTheme.typography.titleMedium
                    )
                } else {
                    Text(stringResource(currentLabel))
                }
            },
            navigationIcon = {
                if (isEstablishment || isRecurring) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                }
            },
            actions = {
                if (isDashboard) {
                    IconButton(onClick = onOpenRecurring) {
                        Icon(
                            imageVector = Icons.Filled.Autorenew,
                            contentDescription = "Recorrências"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Configurações"
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = HeaderBackground,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            )
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            thickness = 1.dp
        )
    }
}
