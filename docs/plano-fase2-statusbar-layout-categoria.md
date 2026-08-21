# PLANO DE EXECUÇÃO — Fase 2: Status Bar, Layout do Salvar e Categoria Inteligente

> Stack confirmado: **Jetpack Compose + Material 3** (Compose BOM `2026.06.00`, `material-icons-core` + `material-icons-extended` já disponíveis). O formulário já usa `SegmentedButton` (Entrada/Saída) e inputs `OutlinedTextField` com `RoundedCornerShape(12.dp)` e foco verde.

## Índice de arquivos-alvo

| Seção | Arquivo | Ação |
|---|---|---|
| 1 | `app/src/main/java/br/com/comercio/presentation/theme/Color.kt` | Adicionar cor do cabeçalho |
| 1 | `app/src/main/java/br/com/comercio/MainActivity.kt` | Configurar status bar com ícones escuros |
| 1 | `app/src/main/java/br/com/comercio/presentation/ComercioApp.kt` | Estender cor do cabeçalho até a status bar |
| 2 | `app/src/main/java/br/com/comercio/presentation/ui/features/add/AddTransactionScreen.kt` | Reestruturar layout (botão fixo na base) |
| 3 | `app/src/main/java/br/com/comercio/data/local/database/dao/TransactionDao.kt` | Query de categorias distintas |
| 3 | `app/src/main/java/br/com/comercio/domain/repository/TransactionRepository.kt` | Expor `observeCategories()` |
| 3 | `app/src/main/java/br/com/comercio/data/repository/TransactionRepositoryImpl.kt` | Implementar `observeCategories()` |
| 3 | `app/src/main/java/br/com/comercio/presentation/ui/features/add/AddTransactionViewModel.kt` | Estado de categorias + `addCategory()` |
| 3 | `app/src/main/java/br/com/comercio/presentation/ui/features/add/AddTransactionRoute.kt` | Coletar e repassar categorias |
| 3 | `app/src/main/java/br/com/comercio/presentation/ui/features/add/components/CategoryDropdown.kt` | **Novo** componente de dropdown |
| 3 | `app/src/main/java/br/com/comercio/presentation/ui/features/add/AddTransactionScreen.kt` | Trocar `FormTextField` de categoria pelo dropdown |

---

# 1. INTEGRAÇÃO DA STATUS BAR (Coloração Elegante)

**Objetivo:** eliminar o "bloco branco duro" no topo, estendendo a cor do cabeçalho até a Status Bar, com ícones de sistema em modo escuro (dark icons).

### 1.1 Adicione a cor do cabeçalho (Off-White esverdeada)

Em `Color.kt`, adicione logo após `Background`:

```kotlin
val HeaderBackground = Color(0xFFF4F9F6)
```

### 1.2 Configure a Status Bar com ícones escuros

Em `MainActivity.kt`:

1. Adicione o import:
```kotlin
import androidx.activity.SystemBarStyle
```

2. Substitua a chamada `enableEdgeToEdge()` atual por:
```kotlin
enableEdgeToEdge(
    statusBarStyle = SystemBarStyle.light(
        scrim = android.graphics.Color.TRANSPARENT,
        darkScrim = android.graphics.Color.TRANSPARENT
    ),
    navigationBarStyle = SystemBarStyle.light(
        scrim = android.graphics.Color.TRANSPARENT,
        darkScrim = android.graphics.Color.TRANSPARENT
    )
)
```

> `SystemBarStyle.light(...)` aplica **ícones escuros** na barra (equivalente ao `windowLightStatusBar = true` no XML) e mantém a barra transparente (`scrim = TRANSPARENT`) para que a cor do app "vaze" por trás.

### 1.3 Estenda a cor do cabeçalho até a Status Bar

Em `ComercioApp.kt`:

1. Adicione os imports:
```kotlin
import androidx.compose.foundation.background
import br.com.comercio.presentation.theme.HeaderBackground
```

2. No `Scaffold`, dentro do bloco `topBar`, envolva o `Column` com `Modifier.background(HeaderBackground)` e troque `containerColor` de `Color.Transparent` para `HeaderBackground`:

```kotlin
topBar = {
    if (currentLabel != null) {
        Column(
            modifier = Modifier.background(HeaderBackground)
        ) {
            CenterAlignedTopAppBar(
                title = { /* mantém como está */ },
                navigationIcon = { /* mantém como está */ },
                actions = { /* mantém como está */ },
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
}
```

**Por que funciona:** com `enableEdgeToEdge()`, o `CenterAlignedTopAppBar` aplica internamente o inset da Status Bar e pinta seu `containerColor` por toda a altura (incluindo atrás dos ícones do sistema). Definir `containerColor = HeaderBackground` substitui o fundo branco/transparente anterior e unifica o cabeçalho com a Status Bar.

> Opcional (consistência global): se quiser que a tela inteira (não só o cabeçalho) use o off-white esverdeado, altere também `Background` em `Color.kt` para `Color(0xFFF4F9F6)`. Por padrão, mantenha o conteúdo (`Background = 0xFFF8F9FA`) e o cabeçalho (`0xFFF4F9F6`) levemente distintos.

---

# 2. AJUSTE DE LAYOUT DO BOTÃO SALVAR (Aproveitamento de Espaço)

**Objetivo:** fazer o botão "Salvar" descer até a base da tela, logo acima da Bottom Navigation, com respiro inferior de 16–24dp.

### 2.1 Estratégia de peso (`weight(1f)`)

A área rolável do formulário passa a ter `weight(1f)`, ocupando todo o espaço disponível e **empurrando o botão para a base**. Insira um `Spacer` de respiro acima do botão.

**Regra:** o `weight(1f)` pode ser aplicado (a) na área de conteúdo rolável, ou (b) em um `Spacer` acima do botão quando a área não é rolável. Neste caso, aplique na área rolável — é a forma correta de garantir que, com pouco conteúdo, o botão fique colado na base.

### 2.2 Reestruture o `Column` raiz em `AddTransactionScreen.kt`

Substitua a estrutura atual (um único `Column` com `verticalScroll` e o `Button` dentro) pela estrutura abaixo:

```kotlin
Column(
    modifier = Modifier
        .fillMaxSize()
        .imePadding()
) {
    // Área rolável — weight(1f) empurra o botão para a base
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = if (isEditing) "Editar transação" else "Nova transação",
            style = MaterialTheme.typography.headlineSmall
        )
        TypeSelector(
            selected = formState.type,
            onSelect = onTypeSelected,
            enabled = !saving
        )
        FormTextField(
            value = formState.amountText,
            onValueChange = onAmountChanged,
            label = "Valor",
            errorMessage = amountError,
            keyboardType = KeyboardType.Decimal,
            prefixText = "R$"
        )
        CategoryDropdown( /* ver Seção 3 */ )
        FormTextField(
            value = formState.descriptionText,
            onValueChange = onDescriptionChanged,
            label = "Descrição (opcional)",
            imeAction = ImeAction.Done,
            singleLine = false,
            leadingIcon = Icons.Filled.Edit
        )
    }

    // Respiro entre o conteúdo e o botão
    Spacer(modifier = Modifier.height(16.dp))

    // Botão fixo na base
    Button(
        onClick = onSubmit,
        enabled = !saving,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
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

    // Respiro inferior (16–24dp) acima da Bottom Navigation
    Spacer(modifier = Modifier.height(24.dp))
}
```

**Notas de implementação:**
- O `Column` raiz agora é `fillMaxSize()` (não mais `fillMaxWidth().verticalScroll(...)`).
- O `padding(16.dp)` horizontal foi movido para dentro (na área rolável e no botão), pois o botão precisa se estender até as bordas laterais respeitando o `16.dp`.
- Mantenha `imePadding()` no `Column` raiz para o teclado não cobrir o botão.
- O `Spacer` final de `24.dp` garante o respiro acima da Bottom Navigation; ajuste entre `16.dp` e `24.dp` conforme o design.

---

# 3. CAMPO DE CATEGORIA INTELIGENTE (ExposedDropdownMenu com Cadastro Dinâmico)

**Objetivo:** campo editável que abre uma lista suspensa com categorias existentes e permite criar uma nova categoria na hora.

### 3.1 Camada de dados — consulta de categorias distintas

Em `TransactionDao.kt`, adicione:

```kotlin
@Query("SELECT DISTINCT category FROM transactions ORDER BY category COLLATE NOCASE ASC")
abstract fun observeCategories(): Flow<List<String>>
```

### 3.2 Domínio — interface do repositório

Em `TransactionRepository.kt`, adicione ao corpo da interface:

```kotlin
fun observeCategories(): Flow<List<String>>
```

### 3.3 Dados — implementação do repositório

Em `TransactionRepositoryImpl.kt`, adicione:

```kotlin
override fun observeCategories(): Flow<List<String>> = transactionDao.observeCategories()
```

### 3.4 ViewModel — estado de categorias + cadastro dinâmico

Em `AddTransactionViewModel.kt`:

1. Adicione os imports:
```kotlin
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
```

2. Adicione os campos de estado e o `init`:

```kotlin
private val _categories = MutableStateFlow<List<String>>(emptyList())
val categories: StateFlow<List<String>> = _categories.asStateFlow()

private val dbCategories = MutableStateFlow<List<String>>(emptyList())
private val localCategories = mutableListOf<String>()

init {
    viewModelScope.launch {
        repository.observeCategories()
            .catch { emit(emptyList()) }
            .collect { fromDb ->
                dbCategories.value = fromDb
                _categories.value = (fromDb + localCategories)
                    .distinctBy { it.trim().lowercase() }
            }
    }
}
```

3. Adicione o método de cadastro dinâmico (insere na lista local imediatamente):

```kotlin
fun addCategory(category: String) {
    val trimmed = category.trim()
    if (trimmed.isEmpty()) return
    if (localCategories.none { it.equals(trimmed, ignoreCase = true) }) {
        localCategories.add(trimmed)
    }
    _categories.value = (dbCategories.value + localCategories)
        .distinctBy { it.trim().lowercase() }
    _formState.update { it.copy(categoryText = trimmed) }
}
```

> A nova categoria entra **apenas na lista local em memória** (sugestões). Ela passa a existir no banco quando a transação for salva, e reaparecerá em sessões futuras via `observeCategories()` (query `DISTINCT`).

### 3.5 Route — coletar e repassar categorias

Em `AddTransactionRoute.kt`:

1. Colete o estado:
```kotlin
val categories by viewModel.categories.collectAsStateWithLifecycle()
```

2. Passe para a tela (adicione os novos parâmetros):
```kotlin
AddTransactionScreen(
    formState = formState,
    uiState = uiState,
    categories = categories,
    onAddCategory = viewModel::addCategory,
    onTypeSelected = viewModel::onTypeSelected,
    onAmountChanged = viewModel::onAmountChanged,
    onCategoryChanged = viewModel::onCategoryChanged,
    onDescriptionChanged = viewModel::onDescriptionChanged,
    onSubmit = viewModel::submit,
    isEditing = editing
)
```

### 3.6 Novo componente — `CategoryDropdown.kt`

Crie o arquivo `app/src/main/java/br/com/comercio/presentation/ui/features/add/components/CategoryDropdown.kt`:

```kotlin
package br.com.comercio.presentation.ui.features.add.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuBoxScope
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDropdown(
    value: String,
    onValueChange: (String) -> Unit,
    categories: List<String>,
    onAddCategory: (String) -> Unit,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val query = value.trim()

    // Filtra categorias conforme o texto digitado (case-insensitive)
    val filtered = if (query.isEmpty()) {
        categories
    } else {
        categories.filter { it.contains(query, ignoreCase = true) }
    }

    // Verifica se o texto digitado já existe como categoria
    val exactMatch = categories.any { it.equals(query, ignoreCase = true) }
    val showAddNew = query.isNotEmpty() && !exactMatch

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = { Text("Categoria") },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Filled.Sell, contentDescription = null) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            isError = errorMessage != null,
            supportingText = { if (errorMessage != null) Text(errorMessage) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            singleLine = true
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            filtered.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category) },
                    onClick = {
                        onValueChange(category)
                        expanded = false
                    }
                )
            }

            if (showAddNew) {
                DropdownMenuItem(
                    text = { Text("✨ Adicionar nova categoria: '$query'") },
                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = {
                        onAddCategory(query)
                        expanded = false
                    }
                )
            }
        }
    }
}
```

**Pontos-chave do componente:**
- `menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)` permite que o campo seja **editável** e abra o menu ao clicar.
- `onValueChange` seta `expanded = true` para que **digitar** também abra a lista.
- O `trailingIcon` usa `ExposedDropdownMenuDefaults.TrailingIcon(expanded)` (seta que gira ao abrir/fechar).
- A opção "✨ Adicionar nova categoria" só aparece quando o texto digitado não corresponde (case-insensitive) a nenhuma categoria existente.
- O `shape = RoundedCornerShape(12.dp)` mantém a identidade visual dos demais inputs.

### 3.7 Integre o dropdown na tela

Em `AddTransactionScreen.kt`:

1. Atualize a assinatura da função adicionando:
```kotlin
categories: List<String>,
onAddCategory: (String) -> Unit,
```

2. Adicione os imports:
```kotlin
import br.com.comercio.presentation.ui.features.add.components.CategoryDropdown
```

3. Substitua o `FormTextField` de categoria pelo novo componente:
```kotlin
CategoryDropdown(
    value = formState.categoryText,
    onValueChange = onCategoryChanged,
    categories = categories,
    onAddCategory = onAddCategory,
    errorMessage = categoryError
)
```

---

## Verificação pós-implementação

- Compilar: `gradlew.bat :app:assembleDebug`.
- Rodar os testes de unidade existentes: `gradlew.bat :app:testDebugUnitTest`.
- Checar manualmente:
  1. Status Bar com fundo `#F4F9F6` e ícones escuros (sem bloco branco).
  2. Botão Salvar na base, acima da Bottom Navigation, com respiro de 24dp.
  3. Campo Categoria: digitar filtra a lista; texto novo exibe "✨ Adicionar nova categoria"; clicar insere e fecha o menu.
