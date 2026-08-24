package br.com.comercio.presentation.ui.features.establishment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

@Composable
fun EstablishmentScreen(
    uiState: EstablishmentUiState,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit,
    onProtectionChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDisableProtectionDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Como você chama suas finanças?",
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            text = "Esse nome aparecerá no início do aplicativo.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = uiState.input,
            onValueChange = onNameChange,
            label = { Text("Nome das suas finanças") },
            singleLine = true,
            isError = uiState.error != null,
            supportingText = uiState.error?.let { message -> { Text(message) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth()
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("Proteção do aplicativo", style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (uiState.protectionEnabled) {
                    "Biometria ou bloqueio do aparelho será solicitado ao abrir."
                } else {
                    "O aplicativo abrirá sem solicitar autenticação."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.protectionEnabled) "Proteção ativada" else "Proteção desativada",
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = uiState.protectionEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) onProtectionChanged(true)
                        else showDisableProtectionDialog = true
                    }
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Button(
            onClick = onSave,
            enabled = uiState.input.isNotBlank() && !uiState.isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Salvar")
        }
    }

    if (showDisableProtectionDialog) {
        AlertDialog(
            onDismissRequest = { showDisableProtectionDialog = false },
            title = { Text("Desativar proteção?") },
            text = {
                Text("O aplicativo deixará de pedir biometria ou bloqueio do aparelho ao abrir.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisableProtectionDialog = false
                    onProtectionChanged(false)
                }) { Text("Desativar") }
            },
            dismissButton = {
                TextButton(onClick = { showDisableProtectionDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
