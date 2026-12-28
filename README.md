# Finanças (Comercio)

App Android de controle financeiro (entradas, saídas, recorrências e métricas) em Kotlin + Jetpack Compose — voltado a finanças pessoais e pequenos comércios.

Aplicativo **100% offline** para registrar entradas e saídas de dinheiro de forma simples, com todo o histórico guardado com criptografia no próprio celular — nada vai para a internet.

![Kotlin](https://img.shields.io/badge/Kotlin-2.3.21-purple)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue)
![minSdk](https://img.shields.io/badge/minSdk-24-green)
![targetSdk](https://img.shields.io/badge/targetSdk-36-brightgreen)
![AGP](https://img.shields.io/badge/AGP-8.13.2-orange)

---

## Sumário

- [Sobre o projeto](#sobre-o-projeto)
- [Funcionalidades](#funcionalidades)
- [Tecnologias](#tecnologias)
- [Como rodar](#como-rodar)
- [Estrutura do projeto](#estrutura-do-projeto)
- [Testes](#testes)
- [Decisões técnicas (leia antes de mexer no código)](#decisões-técnicas-leia-antes-de-mexer-no-código)
- [Limitações conhecidas](#limitações-conhecidas)
- [Próximas etapas](#próximas-etapas)
- [Como verificar se está tudo funcionando](#como-verificar-se-está-tudo-funcionando)

---

## Sobre o projeto

O **Comercio** (exibido como **Finanças** no aparelho) ajuda a controlar o caixa no dia a dia: registrar o que entrou e o que saiu, gerenciar lançamentos recorrentes com projeção futura, acompanhar o fluxo de caixa por mês, visualizar métricas mensais de gastos e consultar o histórico por período.

**Por que offline?** O uso não depende de internet. Tudo fica no aparelho, protegido com criptografia forte (SQLCipher + Android Keystore), bloqueio opcional por biometria/credencial do dispositivo e `FLAG_SECURE` contra capturas de tela.

O projeto segue regras rígidas de qualidade: código em Kotlin nativo, interface com Material 3, dados criptografados e decisões técnicas auditadas e registradas neste documento.

## Funcionalidades

**Telas e navegação (4 abas na barra inferior + 2 telas secundárias + fluxo inicial/bloqueio):**
- **Setup inicial e proteção opcional (`InitialSetupScreen` / `LockedScreen`):** na primeira abertura, guia o usuário em 2 passos — definir o nome exibido no app e escolher entre **usar biometria ou bloqueio do aparelho** (quando disponível) ou **continuar sem proteção**. Quando ativa, a proteção exige autenticação via `BiometricPrompt` ao abrir e após 5 minutos de inatividade em segundo plano. A abertura do banco criptografado ocorre em segundo plano (`DatabasePreparationScreen`) com opção de tentar novamente em caso de falha.
- **Início / Painel (`dashboard` — aba 1):** "Fluxo de Caixa" com abas por período (`Jan`..`Dez` e `Geral`), cards clicáveis de **Entrada** e **Saída** (detalhando **Confirmado**, **Previsto** e barra de progresso; o toque abre o formulário já com o tipo selecionado), card de **Saldo projetado do mês**, gráfico donut com o **Saldo Atual** no centro (vermelho se negativo, verde se positivo) e lista **Maiores Gastos** por categoria. A barra superior dá acesso a **Configurações** (esquerda) e **Recorrências** (direita).
- **Adicionar (`add` — aba 2):** criação e edição de lançamentos (`Nova Transação`) com seletor Entrada/Saída, sugestões rápidas (presets de receitas/despesas ou personalizado), valor em `R$`, categoria com sugestões e cadastro rápido, descrição opcional e chave **"Repetir esta transação"** (frequência mensal, semanal ou anual e dia/mês de vencimento). Inclui validação, proteção contra envio duplo e escolha de escopo/vigência ao editar lançamentos recorrentes (apenas este lançamento ou este e os próximos, a partir do mês atual ou do próximo mês).
- **Histórico (`history` — aba 3):** abas por período (`Jan`..`Dez` e `Geral`, com carregamento paginado em `Geral`), lista agrupada por dia ("Hoje", "Ontem", `dd/MM`) com cabeçalhos fixos, sinais `+` / `−` e rótulo **Previsto** para projeções recorrentes. Gestos de arrastar (*swipe*) revelam ações para **editar** ou **excluir** lançamentos confirmados, ou **confirmar pagamento** / **excluir previsão** do mês.
- **Métricas (`metrics` — aba 4):** gráfico de barras comparando os gastos realizados nos últimos **3, 6 ou 12 meses**, com destaque para o mês atual. Em builds de debug, oferece alternador opcional de dados de exemplo (sem gravar lançamentos).
- **Recorrências (`recurring`, `recurring/new`, `recurring/edit` — tela secundária):** lista e gerenciamento de assinaturas/lançamentos recorrentes mensais, semanais ou anuais com presets de serviços, edição com versionamento por vigência (mês atual ou próximo mês), ativar/pausar e exclusão preservando transações já geradas. O processamento automático no vencimento e *catch-up* rodam via `WorkManager` (`RecurringTransactionWorker` + `RecurringBootReceiver`), com proteção contra duplicidade.
- **Configurações / Estabelecimento (`establishment` — tela secundária):** permite editar o nome exibido no topo do painel, ativar/desativar a proteção biométrica (com diálogo de confirmação ao desativar) e alternar o **Modo escuro** (tema claro/escuro persistido).

**Infraestrutura e recursos adicionais:**
- **Criptografia e proteção:** banco Room cifrado com SQLCipher, passphrase de 32 bytes protegida por chave AES-256-GCM no Android Keystore, `FLAG_SECURE` na janela principal e `android:allowBackup="false"` no manifesto.
- **Exportação CSV pronta no código:** motor de exportação (`CsvExportService` / `CsvExportProvider`) implementado e testado com sanitização anti-injeção de fórmulas (ainda sem botão/tela na UI — ver [Próximas etapas](#próximas-etapas)).

## Tecnologias

| Tecnologia | O que é | Para que serve no app |
|---|---|---|
| **Kotlin** 2.3.21 | Linguagem de programação moderna da JetBrains | Todo o código do app |
| **Jetpack Compose** (BOM 2026.06.00 / Material 3) | Kit de interface gráfica oficial do Android | Telas, gráficos, tema claro/escuro e formulários |
| **Room** 2.8.4 (schema v6) | Banco de dados local oficial do Android (SQLite) | Persistência de transações, recorrências, versões e exclusões |
| **SQLCipher** 4.18.0 | Criptografia de banco de dados (padrão bancário) | Cifra o arquivo SQLite no aparelho |
| **Android Keystore** | Cofre de segurança do próprio sistema | Protege a chave AES-256-GCM que cifra a passphrase do banco |
| **AndroidX Biometric** 1.1.0 | API oficial de biometria e credencial do aparelho | Bloqueio opcional do app ao abrir |
| **WorkManager** 2.10.1 | Agendador de tarefas em segundo plano do Android | Materialização diária e *catch-up* de lançamentos recorrentes |
| **Navigation Compose** 2.9.8 | Navegação oficial entre telas | 4 abas inferiores + telas secundárias (Configurações e Recorrências) |
| **JUnit + MockK + Room Testing** | Testes unitários e instrumentados | Valida regras de negócio, migrações e concorrência |

**Versões de infraestrutura:** AGP 8.13.2, Gradle 9.3.1 (wrapper), KSP 2.3.9, JDK 17+, `compileSdk 37`, `targetSdk 36`, `minSdk 24` (Android 7.0+).

## Como rodar

**Pré-requisitos:**
- Android Studio (versão recente; usa JDK 17+ embutido)
- Um celular Android (7.0 ou superior) com depuração USB ativada, **ou** um emulador criado no Android Studio (ex.: Pixel 8, imagem "API 36")

**Passos:**
1. Abra o projeto no Android Studio (File → Open → selecione a pasta do projeto).
2. Rode **Sync Project with Gradle Files** (o botão do elefante 🐘 ou File → Sync).
3. Clique em **Run** (▶ verde), escolha o aparelho/emulador e aguarde instalar.
4. Na primeira abertura, conclua o setup inicial (nome e proteção opcional); em seguida o app abre com as 4 abas (**Início**, **Adicionar**, **Histórico**, **Métricas**) na barra inferior e os atalhos de **Configurações** e **Recorrências** na barra superior do painel.

**Atalhos pelo terminal** (opcional, exige JDK 17+ no PATH):
```bash
./gradlew :app:assembleDebug              # gera o APK de teste
./gradlew testDebugUnitTest               # roda os testes unitários
./gradlew connectedDebugAndroidTest       # roda os testes instrumentados (requer emulador/aparelho)
```

## Estrutura do projeto

```text
app/src/main/java/br/com/comercio/
├── ComercioApplication.kt          # Inicialização do app e agendamento do WorkManager
├── MainActivity.kt                 # Setup inicial, BiometricPrompt, preparo do banco e tema
├── background/                     # Worker periódico/catch-up, cálculo de vencimentos e BootReceiver
├── data/                           # Camada de dados
│   ├── export/                     #   Motor de exportação CSV + sanitização anti-fórmula
│   ├── local/database/             #   AppDatabase (Room v6 + SQLCipher), Converters e DAOs
│   ├── local/preferences/          #   Preferências de segurança, nome exibido e tema escuro
│   ├── local/security/             #   KeyManager (AES-256-GCM no Android Keystore)
│   ├── model/                      #   Entidades: Transaction, Recurring, RecurringVersion, Exclusion
│   └── repository/                 #   Implementações dos repositórios e RepositoryProvider
├── domain/                         # Regras de negócio puras e contratos
│   ├── model/                      #   Modelos de domínio (ex.: TransactionListItem)
│   ├── recurring/                  #   Projeções, chaves de período, vigência e descrições
│   └── repository/                 #   Interfaces dos repositórios
└── presentation/                   # Camada visual (Compose)
    ├── ComercioApp.kt              #   Scaffold, barra inferior (4 abas) e NavHost
    ├── ComercioTopBar.kt           #   Barra superior com atalhos de Configurações e Recorrências
    ├── navigation/Destination.kt   #   Rotas das abas e telas secundárias
    ├── theme/                      #   Tema claro/escuro e cores semânticas
    └── ui/
        ├── common/                 #   Formatadores, MonthPeriod, ícones, UiState e mensagens de erro
        ├── setup/                  #   InitialSetupScreen (onboarding em 2 passos)
        └── features/               #   add, dashboard, establishment, history, metrics, recurring
            └── (padrão Route + Screen + ViewModel)

app/src/test/                       # 19 arquivos de testes unitários (66 testes @Test)
app/src/androidTest/                # 2 arquivos de testes instrumentados (4 testes @Test)
app/schemas/                        # Esquemas exportados do Room (versões 1 a 6 — versionar!)
```

**Padrão das telas:** cada feature é organizada em `Route` (liga a tela ao ViewModel), `Screen` (desenha apenas o estado recebido) e `ViewModel` (regras e estado), facilitando testes e manutenção.

## Testes

### Testes unitários (19 arquivos — 66 testes)

```bash
./gradlew testDebugUnitTest
```

- **Sanitização e exportação CSV** (`CsvExportServiceTest` — 1 arquivo, 11 testes): neutraliza injeção de fórmulas (CWE-1236) em campos iniciados com `=`, `+`, `-`, `@` e `\t`, remove quebras de linha, aplica aspas/escape e valida linhas geradas pelo `CsvFormatter`.
- **Adicionar, editar e validar lançamentos** (`AddTransactionViewModelTest`, `EditTransactionViewModelTest`, `TransactionValidatorTest` — 3 arquivos, 15 testes): persistência no caminho feliz, validações de valor (inválido, negativo, mais de 2 casas decimais, fora da faixa de centavos `Long`) e categoria vazia, descrição opcional, proteção contra clique duplo, presets, preservação de identidade ao editar e edição de lançamentos recorrentes (somente a ocorrência atual ou futuros).
- **Recorrências, vencimentos, projeções e repositório** (`RecurringDueDateTest`, `RecurringDescriptionTest`, `RecurringEffectivePeriodTest`, `RecurringMaterializedPeriodsTest`, `RecurringPeriodKeyTest`, `RecurringProjectionTest`, `RecurringFormViewModelTest`, `RecurringValidatorTest`, `TransactionRepositoryImplTest` — 9 arquivos, 25 testes): vencimento mensal/semanal/anual (inclusive dia 31 em meses curtos), chaves semanais ISO na virada de ano, versionamento por mês de vigência, prevenção de projeções duplicadas ou infinitas no histórico e regras do formulário de recorrências.
- **Métricas** (`CompactCurrencyFormatterTest`, `MetricsPeriodMapperTest`, `SampleChartDataTest` — 3 arquivos, 8 testes): mapeamento de janelas de 3, 6 e 12 meses com preenchimento de meses zerados, formatação compacta de valores, blindagem contra valores negativos e estabilidade dos dados de exemplo.
- **Configurações e utilitários de UI** (`EstablishmentViewModelTest`, `MonthPeriodTest`, `UserErrorMessageTest` — 3 arquivos, 7 testes): pré-preenchimento e salvamento do nome sem espaços extras, rejeição de nome em branco, alteração da preferência de proteção, limites de `MonthPeriod` no último dia do mês e mensagens amigáveis sem expor erros técnicos.

### Testes instrumentados (2 arquivos — 4 testes)

```bash
./gradlew connectedDebugAndroidTest
```

- **Migrações do Room** (`AppDatabaseMigrationTest` — 3 testes): valida `MIGRATION_3_4` (conversão de valores monetários para centavos `INTEGER` e *backfill* de `recurringPeriodKey`), `MIGRATION_4_5` (criação da versão inicial em `recurring_transaction_versions`) e `MIGRATION_5_6` (substituição de índices redundantes).
- **Concorrência de recorrências** (`RecurringTransactionConcurrencyTest` — 1 teste): garante que duas materializações concorrentes (`processDue`) para o mesmo período criem exatamente 1 transação no banco.

## Decisões técnicas (leia antes de mexer no código)

Este projeto tem regras rígidas decididas e verificadas em fontes oficiais. **Não reverta sem motivo forte.**

**Regras de qualidade:**
- Kotlin nativo (sem Flutter/React Native); sem código comentado; manter arquivos coesos e curtos.
- *Fail-fast*: erros de segurança/consistência nunca têm "fallback silencioso" — o app interrompe a operação e exibe erro amigável ao usuário (`UserErrorMessage`).
- Sem APIs deprecadas (`androidx.security:security-crypto` foi **rejeitado** — deprecado oficialmente desde jul/2025; usamos o Android Keystore diretamente via `KeyManager`).
- Mudanças cirúrgicas: alterar apenas o necessário, sem refatorar código adjacente fora do escopo.

**Restrições de versão (verificadas em fontes oficiais):**
- **AGP 8.13.2 — nunca 9.x.** O AGP 9 remove o plugin `org.jetbrains.kotlin.android` usado pelo projeto. A linha 8.x termina no 8.13.
- **Gradle 9.3.1** (wrapper versionado) e **KSP 2.3.9** (exige AGP ≥ 8.10).
- **Room 2.8.4 — nunca Room 3.x** (mudou de pacote e perdeu recursos utilizados aqui).
- **SQLCipher**: sempre o artefato `net.zetetic:sqlcipher-android` (o `android-database-sqlcipher` está descontinuado desde 2023).
- **lifecycle 2.10.0** (2.11.0 exige AGP 9.1+ — já testado e rejeitado).
- **compileSdk 37 / targetSdk 36**: o aviso do AGP sobre `compileSdk 37` é suprimido intencionalmente (`android.suppressUnsupportedCompileSdk=37.0` em `gradle.properties`).
- Todas as versões ficam centralizadas no `gradle/libs.versions.toml` (Version Catalog) e são referenciadas via `libs.xxx` nos arquivos de build.

**Regras de segurança e dados:**
- SQLCipher 4.x **não carrega a biblioteca nativa sozinho**: `System.loadLibrary("sqlcipher")` é obrigatório (feito em `AppDatabase.build()`).
- Toda operação de chave passa pelo `KeyManager` (chave AES-256-GCM no Android Keystore + passphrase de 32 bytes cifrada; se o banco existir sem chave válida, lança `KeyManagerException` em vez de recriar a chave).
- Proteção biométrica (`BiometricPrompt`) é opcional no setup inicial e configurável em Configurações; `FLAG_SECURE` é aplicado na `MainActivity` e `android:allowBackup="false"` (com `dataExtractionRules` e `fullBackupContent`) impede backup/restauração do banco cifrado sem a chave do Keystore.
- Valores monetários são armazenados no SQLite em **centavos (`Long`/`INTEGER`)** (migrado na versão 4 do banco), convertidos via `Converters` para `BigDecimal` com no máximo 2 casas decimais. Toda alteração de esquema exige `Migration` explícita e exportação do schema em `app/schemas/` (atual: v6).
- `Context` nunca em campo estático; nenhum segredo em logs.

**Outras decisões:**
- Datas com `java.util.Calendar` — **nunca** `java.time` (`minSdk 24` sem desugaring).
- Sem Hilt/Koin — injeção de dependência manual e simples (`RepositoryProvider`).
- ViewModels criados com `viewModelFactory` + `APPLICATION_KEY`.
- Coroutines: **nunca engolir cancelamento** (`CancellationException` deve ser relançada; cuidado com `runCatching`).
- Estado de guarda (ex.: "salvando") é atualizado **antes** de disparar a coroutine.
- Processamento de recorrências em segundo plano agendado via `WorkManager` (`RecurringScheduler` + `RecurringBootReceiver`), com chave única `(recurringTransactionId, recurringPeriodKey)` no banco para impedir duplicidade.
- Ao adicionar bibliotecas AndroidX: conferir `aar-metadata.properties` (campos `minAndroidGradlePluginVersion`/`minCompileSdk`) **antes** de fixar a versão.

## Limitações conhecidas

Aceitas de propósito nesta fase (não são bugs):
- O período selecionado no painel e no histórico volta ao mês corrente ao reabrir o app (não persiste entre sessões).
- O formulário de valor não aceita separador de milhar (`"1.234,56"` é rejeitado; `"1234,56"` é aceito) e limita o valor a até 2 casas decimais.
- Parte das mensagens de validação e rótulos permanece no código Kotlin (além de `strings.xml`).
- A detecção de "disco cheio" na exportação CSV depende da mensagem da `IOException` (`"No space"`).
- O motor de exportação CSV (`CsvExportService`) ainda não possui tela/botão conectado na interface.

## Próximas etapas

1. Conectar tela/ação de exportação CSV ao motor `CsvExportService` já implementado e testado.
2. Integrar busca textual no Histórico para filtrar lançamentos por categoria/descrição.
3. Expandir cobertura de testes instrumentados para fluxos de UI (Compose).
4. Avaliar novas entidades (ex.: produtos, vendas) conforme evolução do app.

## Como verificar se está tudo funcionando

1. **Sync** no Android Studio sem erros.
2. `./gradlew :app:assembleDebug` gera o APK.
3. **Teste de ponta a ponta:** rodar no aparelho/emulador; concluir o setup inicial (nome e proteção opcional); navegar pelas 4 abas (**Início**, **Adicionar**, **Histórico**, **Métricas**) e pelas telas de **Recorrências** e **Configurações** (incluindo alternância de Modo escuro e proteção); adicionar entrada, saída e recorrência; conferir projeções no Painel e Histórico (com confirmação/exclusão por *swipe*) e o gráfico mensal em Métricas.
4. `./gradlew testDebugUnitTest` — 19 arquivos / 66 testes unitários verdes.
5. `./gradlew connectedDebugAndroidTest` (com aparelho/emulador ativo) — 2 arquivos / 4 testes instrumentados verdes.

---

*Projeto privado. Documentação mantida junto ao código — atualize este arquivo ao tomar novas decisões.*
