# PLANO DE EXECUÇÃO — Redesign do Formulário de Transação (Entrada/Saída)

> Stack confirmado no projeto: **Jetpack Compose + Material 3** (Compose BOM `2026.06.00`, Kotlin `2.3.21`).

## 0. PRÉ-REQUISITOS E ARQUIVOS-ALVO

Arquivos que a IA executora deve modificar:

| Arquivo | Ação |
|---|---|
| `gradle/libs.versions.toml` | Adicionar dependência de ícones estendidos |
| `app/build.gradle.kts` | Registrar a dependência |
| `app/src/main/java/br/com/comercio/presentation/theme/Color.kt` | Adicionar novas cores |
| `app/src/main/java/br/com/comercio/presentation/theme/Theme.kt` | Opcional: expor shapes padrão |
| `app/src/main/java/br/com/comercio/presentation/ui/features/add/components/FormTextField.kt` | Refatorar inputs |
| `app/src/main/java/br/com/comercio/presentation/ui/features/add/AddTransactionScreen.kt` | Refatorar seletor de tipo e botão salvar |

**Adicione a dependência de ícones estendidos** (necessária para `AttachMoney`, `Sell`/`Label`, que não existem no pacote `material-icons-core` atualmente usado):

Em `gradle/libs.versions.toml`, no bloco `[libraries]`:
```toml
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
```
Em `app/build.gradle.kts`, no bloco `dependencies`:
```kotlin
implementation(libs.androidx.compose.material.icons.extended)
```

---

## 1. ARQUITETURA VISUAL E CORES (Material 3)

### 1.1 Paleta hexadecimal

Crie em `Color.kt` as seguintes constantes (mantenha as existentes `Primary`, `OnPrimary`, etc.):

```kotlin
// AÇÃO PRINCIPAL (Verde Escuro) — já existe como Primary
val Primary = Color(0xFF00672F)

// ENTRADA (Verde sutil)
val Income = Color(0xFF16A34A)            // acento verde
val IncomeContainer = Color(0xFFE6F4EA)   // fundo verde sutil
val OnIncomeContainer = Color(0xFF166534) // texto verde escuro

// SAÍDA (Vermelho/Rosa sutil)
val Expense = Color(0xFFDC2626)           // acento vermelho
val ExpenseContainer = Color(0xFFFDECEC)  // fundo vermelho/rosa sutil
val OnExpenseContainer = Color(0xFF991B1B)// texto vermelho escuro

// CINZA (fundos/bordas desativadas)
val NeutralSurfaceVariant = Color(0xFFF1F3F4) // fundo desativado / chip inativo
val NeutralOutline = Color(0xFFDADCE0)        // borda desativada
val DisabledContent = Color(0xFF9AA0A6)       // texto/conteúdo desativado
```

### 1.2 Raio de cantos arredondados (shapes)

Padronize com `RoundedCornerShape`:

| Componente | Shape |
|---|---|
| Inputs (OutlinedTextField) | `RoundedCornerShape(12.dp)` |
| Botão Salvar | `RoundedCornerShape(16.dp)` |
| Segmented Buttons (container) | `RoundedCornerShape(50)` (formato pílula) |
| Item do Segmented Button | `SegmentedButtonDefaults.itemShape(...)` |

---

## 2. COMPONENTES PASSO A PASSO

### 2.1 Botões Entrada/Saída → Segmented Buttons

**Objetivo:** substituir o `Row` com dois `FilterChip` (linha 122–135 de `AddTransactionScreen.kt`) por um componente único que preenche toda a largura, com pesos iguais e cor de fundo dinâmica.

**Comandos:**

1. Importe em `AddTransactionScreen.kt`:
```kotlin
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import br.com.comercio.presentation.theme.IncomeContainer
import br.com.comercio.presentation.theme.OnIncomeContainer
import br.com.comercio.presentation.theme.ExpenseContainer
import br.com.comercio.presentation.theme.OnExpenseContainer
import br.com.comercio.presentation.theme.NeutralSurfaceVariant
import br.com.comercio.presentation.theme.DisabledContent
```

2. Reescreva `TypeSelector` conforme abaixo. A cor de fundo deve mudar dinamicamente: quando selecionado, use `IncomeContainer`/`ExpenseContainer`; quando inativo, use `NeutralSurfaceVariant`:
```kotlin
@Composable
private fun TypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
    enabled: Boolean
) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth()
    ) {
        TransactionType.entries.forEachIndexed { index, type ->
            val isIncome = type == TransactionType.INCOME
            val selected = selected == type
            SegmentedButton(
                selected = selected,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = TransactionType.entries.size
                ),
                enabled = enabled,
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = if (isIncome) IncomeContainer else ExpenseContainer,
                    activeContentColor = if (isIncome) OnIncomeContainer else OnExpenseContainer,
                    inactiveContainerColor = NeutralSurfaceVariant,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledContainerColor = NeutralSurfaceVariant,
                    disabledContentColor = DisabledContent
                )
            ) {
                Text(if (isIncome) "Entrada" else "Saída")
            }
        }
    }
}
```
3. Nota: `SingleChoiceSegmentedButtonRow` é um `RowScope`; o `SegmentedButton` já aplica `Modifier.weight(1f)` por padrão, garantindo preenchimento igual da largura. Não aplique `FilterChip` nem `Arrangement.spacedBy` aqui.

### 2.2 Inputs (Valor, Categoria, Descrição) → estilo minimalista

**Objetivo:** remover bordas pretas pesadas e aplicar estilo `OutlinedTextField` limpo com cantos de `12.dp`, `leadingIcon` e `prefix`.

**Comandos para `FormTextField.kt`:**

1. Importe:
```kotlin
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
```

2. Adicione dois parâmetros opcionais à assinatura de `FormTextField`:
```kotlin
fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    singleLine: Boolean = true,
    leadingIcon: ImageVector? = null,
    prefixText: String? = null
)
```

3. Configure o `OutlinedTextField` com os novos parâmetros:
```kotlin
OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    leadingIcon = leadingIcon?.let {
        { androidx.compose.material3.Icon(imageVector = it, contentDescription = null) }
    },
    prefix = prefixText?.let {
        { Text(it, color = MaterialTheme.colorScheme.primary) }
    },
    isError = errorMessage != null,
    supportingText = { if (errorMessage != null) Text(errorMessage) },
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    singleLine = singleLine
)
```
4. O `shape = RoundedCornerShape(12.dp)` é o que elimina a borda "genérica" e unifica o raio com o restante da tela.

**Comandos para `AddTransactionScreen.kt` (chamadas dos inputs):**

1. Importe os ícones:
```kotlin
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Edit
```

2. Atualize as três chamadas de `FormTextField`:
```kotlin
FormTextField(
    value = formState.amountText,
    onValueChange = onAmountChanged,
    label = "Valor",
    errorMessage = amountError,
    keyboardType = KeyboardType.Decimal,
    leadingIcon = Icons.Filled.AttachMoney,
    prefixText = "R$"
)

FormTextField(
    value = formState.categoryText,
    onValueChange = onCategoryChanged,
    label = "Categoria",
    errorMessage = categoryError,
    leadingIcon = Icons.Filled.Sell
)

FormTextField(
    value = formState.descriptionText,
    onValueChange = onDescriptionChanged,
    label = "Descrição (opcional)",
    imeAction = ImeAction.Done,
    singleLine = false,
    leadingIcon = Icons.Filled.Edit
)
```
3. Nota de decisão: para o campo **Valor**, use o `prefixText = "R$"` (texto) em vez de ícone de cifrão, pois `AttachMoney` exibe `$` (dólar) e não `R$`. A combinação `leadingIcon + prefix` é a mais fiel ao padrão financeiro brasileiro. Se quiser só um dos dois, priorize o `prefixText`.

### 2.3 Botão Salvar

**Objetivo:** altura fixa de `56.dp`, cantos arredondados `16.dp`, cor de ação principal (verde escuro).

**Comandos:**

1. Importe `RoundedCornerShape` (se ainda não importado).
2. Atualize o `Button` (linha 96–112 de `AddTransactionScreen.kt`):
```kotlin
Button(
    onClick = onSubmit,
    enabled = !saving,
    modifier = Modifier
        .fillMaxWidth()
        .height(56.dp),
    shape = RoundedCornerShape(16.dp)
) {
    if (saving) {
        CircularProgressIndicator(
            modifier = Modifier.height(24.dp),
            strokeWidth = 2.dp,
            color = OnPrimary
        )
    } else {
        Text(if (isEditing) "Atualizar" else "Salvar")
    }
}
```
3. Mantenha a cor padrão (`primary = verde escuro 0xFF00672F`, já configurada no `lightColorScheme`). Não adicione `colors = ButtonDefaults.buttonColors(...)` a menos que queira sobrepor.

---

## 3. REGRAS DE CÓDIGO (Jetpack Compose — Confirmado)

O projeto **já usa Jetpack Compose com Material 3** (não XML). Mantenha esse padrão. Regras de layout que a IA executora deve seguir:

1. **Padding interno da tela:** o `Column` raiz (linha 54–60 de `AddTransactionScreen.kt`) deve manter `Modifier.padding(16.dp)` e `Arrangement.spacedBy(16.dp)` — este é o espaçamento vertical padrão entre todos os componentes. Não reduza abaixo de `16.dp`.
2. **Espaço entre componentes:** use `verticalArrangement = Arrangement.spacedBy(16.dp)` no `Column` raiz. Não use `padding` individual por componente para espaçamento vertical.
3. **Largura total:** todo componente de formulário (seletor, inputs, botão) recebe `Modifier.fillMaxWidth()`.
4. **Pesos iguais:** para dividir a largura em partes iguais (Segmented Buttons), use `Modifier.weight(1f)` dentro de um `RowScope`. Não use larguras fixas em `dp`.
5. **Alturas:** botão de ação `56.dp`; inputs ficam com a altura padrão do `OutlinedTextField` (não fixe altura nos inputs — isso quebra o `supportingText` de erro).
6. **Cantos:** sempre via `RoundedCornerShape`, nunca `shape = null` nem estilos XML.
7. **Ícones:** via `androidx.compose.material.icons.*` (Compose), nunca `drawable` XML para os ícones de input.
8. **Cores:** referencie sempre as constantes de `Color.kt`; não insira hex avulso (`Color(0xFF...)`) diretamente nos componentes.
9. **ImeAction/KeyboardType:** já configurados — preserve `KeyboardType.Decimal` no valor e `ImeAction.Done` na descrição.
10. **Estado `saving`:** preserve a lógica de `CircularProgressIndicator` dentro do botão quando `uiState is AddTransactionUiState.Saving`.

---

## Verificação pós-implementação

- Compilar: `./gradlew :app:assembleDebug` (no Windows: `gradlew.bat :app:assembleDebug`).
- Rodar os testes existentes: `./gradlew :app:testDebugUnitTest` (não devem quebrar — não houve mudança de `ViewModel`/estado, apenas UI).
