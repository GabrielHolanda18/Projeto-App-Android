package br.com.comercio.presentation.ui.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import br.com.comercio.presentation.theme.comercioColors

@Composable
fun InitialSetupScreen(
    initialName: String,
    canUseProtection: Boolean,
    errorMessage: String?,
    onFinish: (String, Boolean) -> Unit
) {
    var step by remember { mutableStateOf(SetupStep.NAME) }
    var name by remember { mutableStateOf(initialName) }
    var protectionEnabled by remember { mutableStateOf(canUseProtection) }
    var nameError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (step == SetupStep.NAME) "Vamos configurar suas finanças" else "Proteja seus dados",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = if (step == SetupStep.NAME) {
                    "Escolha um nome para identificar seu controle financeiro."
                } else {
                    "Escolha como o aplicativo deverá ser protegido ao abrir."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (step == SetupStep.NAME) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(40)
                        nameError = null
                    },
                    label = { Text("Nome das suas finanças") },
                    placeholder = { Text("Ex.: Finanças da Família") },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { message -> { Text(message) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (name.trim().isBlank()) {
                            nameError = "Informe um nome para continuar."
                        } else {
                            step = SetupStep.SECURITY
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("Continuar")
                }
            } else {
                SecurityOption(
                    selected = protectionEnabled,
                    enabled = canUseProtection,
                    title = "Usar biometria ou bloqueio do aparelho",
                    description = "Solicita a confirmação de identidade ao abrir o aplicativo.",
                    onClick = { protectionEnabled = true }
                )
                SecurityOption(
                    selected = !protectionEnabled,
                    enabled = true,
                    title = "Continuar sem proteção",
                    description = "O aplicativo abrirá diretamente, sem solicitar autenticação.",
                    onClick = { protectionEnabled = false }
                )
                if (!canUseProtection) {
                    Text(
                        text = "Para usar proteção, configure uma biometria ou bloqueio de tela no aparelho.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                errorMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { step = SetupStep.NAME },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text("Voltar")
                    }
                    Button(
                        onClick = { onFinish(name.trim(), protectionEnabled) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text("Concluir")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "Você poderá alterar essas escolhas em Configurações.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun SecurityOption(
    selected: Boolean,
    enabled: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.comercioColors.cardBorder
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                enabled = enabled
            )
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

private enum class SetupStep {
    NAME,
    SECURITY
}
