# Finanças (Comercio)

App Android **100% offline** de controle financeiro pessoal e para pequenos comércios, construído em **Kotlin + Jetpack Compose (Material 3)** com visual azul-noite estilo fintech, análises financeiras completas, OCR offline de comprovantes, widget na tela inicial e banco criptografado no próprio aparelho.

[![Android CI](https://github.com/GabrielHolanda18/Projeto-App-Android/actions/workflows/android-ci.yml/badge.svg)](https://github.com/GabrielHolanda18/Projeto-App-Android/actions/workflows/android-ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3.21-7F52FF)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4)
![Room](https://img.shields.io/badge/Room-2.8.4%20(v7)-3DDC84)
![SQLCipher](https://img.shields.io/badge/SQLCipher-4.18.0-0F172A)
![ML Kit OCR](https://img.shields.io/badge/ML%20Kit-OCR%20Offline-FF6F00)
![License](https://img.shields.io/badge/License-MIT-blue)

---

## Telas do app

| Início (Painel) | Extrato limpo | Orçamentos mensais | Recorrências |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" alt="Tela Início" width="200" /> | <img src="docs/screenshots/extrato.png" alt="Tela Extrato" width="200" /> | <img src="docs/screenshots/analises_orcamentos.png" alt="Orçamentos Mensais" width="200" /> | <img src="docs/screenshots/recorrencias.png" alt="Recorrências" width="200" /> |

---

## Sumário

- [Telas do app](#telas-do-app)
- [Sobre o projeto](#sobre-o-projeto)
- [Funcionalidades](#funcionalidades)
- [Arquitetura e Tecnologias](#arquitetura-e-tecnologias)
- [Segurança e Privacidade](#segurança-e-privacidade)
- [Como rodar](#como-rodar)
- [Estrutura do projeto](#estrutura-do-projeto)
- [Testes e CI](#testes-e-ci)
- [Decisões técnicas](#decisões-técnicas)
- [Licença](#licença)

---

## Sobre o projeto

O **Finanças (Comercio)** resolve o controle de caixa do dia a dia sem depender de nuvem, login ou assinatura: todo o histórico fica localmente cifrado no dispositivo com **SQLCipher + Android Keystore**, protegido por biometria opcional, modo privacidade (`R$ ••••`) e `FLAG_SECURE`.

O projeto foi estruturado com foco em **qualidade de produção**: arquitetura em camadas (`data` / `domain` / `presentation`), migrações explícitas e versionadas do Room (v1 → v7), suíte automatizada de **131 testes unitários** + testes instrumentados, e pipeline de **CI no GitHub Actions**.

## Funcionalidades

### Navegação e Visual (Floating Pill Dock + Azul-Noite)
- **Identidade visual Azul-Noite + Índigo:** tema escuro padrão em azul-noite profundo com cards translúcidos, suporte completo a modo claro/escuro e **Floating Pill Dock** com `Início | Extrato | [ + ] | Análises | Recorrências`.
- **Modo Privacidade global (`LocalPrivacyMode`):** botão de olho na barra superior mascara instantaneamente todos os valores monetários (`R$ ••••`) na Home, Extrato, Análises, Recorrências e Widget.
- **Widget na tela inicial (`ComercioWidgetProvider`):** card azul-noite na home do Android exibindo o resumo mensal (respeitando privacidade/bloqueio) e atalho `+` para abrir o lançamento rápido.

### Controle Financeiro e Inteligência Offline
- **Início / Painel (`dashboard`):** arco segmentado colorido por categoria com saldo no centro, cards de Entrada/Saída com projeções, ações rápidas e feed **Hoje / Recentes** otimizado com consulta `LIMIT 5`.
- **Lançamento rápido (`+`) + OCR offline de comprovantes:** teclado numérico próprio estilo fintech (`AmountKeypad`), sugestões de categorias e **leitura offline de cupons/recibos pela câmera ou galeria (ML Kit)** preenchendo automaticamente valor, descrição e categoria sugerida.
- **Extrato inteligente (`history`):** busca em pílula com botão dedicado de **Filtros** (badge numérico + `ModalBottomSheet` agrupando Tipo, Período rápido e Categoria), fileira única de meses, chips removíveis de resumo sob demanda, gestos de *swipe* e toque direto para editar.
- **Análises estilo Monarch (`metrics`) + Orçamentos por categoria:** sub-abas `Fluxo | Gastos | Entradas`, visualização de fluxo proporcional, gráfico de evolução de saldo, barras mensais e **Orçamentos Mensais por Categoria** (Room v7) com barra de progresso verde/amarela/vermelha e alertas visuais ao atingir 80% ou 100% do limite.
- **Recorrências (`recurring`):** gestão de despesas/receitas fixas (mensais, semanais ou anuais), card de total fixo mensal, versionamento por vigência e materialização automática em segundo plano via `WorkManager`.
- **Exportação segura em CSV e Relatório Mensal em PDF (`establishment`):** exportação de lançamentos em **CSV** (com sanitização anti-injeção de fórmulas CWE-1236) e geração de **Relatório Mensal em PDF** A4 100% nativo (`PdfDocument`), ambos via Storage Access Framework (`CreateDocument`), abertura em modo `"wt"` e reautenticação biométrica obrigatória quando a proteção está ativa.

## Arquitetura e Tecnologias

```mermaid
flowchart LR
    UI["Presentation (Jetpack Compose + Material 3 + Widget)"] --> VM["ViewModels (StateFlow / UiState)"]
    VM --> DOM["Domain (Regras, Projeções, OCR Parser, Interfaces)"]
    DOM --> REPO["Data Repositories + Export (CSV / PDF) + ML Kit OCR"]
    REPO --> DB["Room v7 + SQLCipher + Android Keystore"]
    WM["WorkManager (Recorrências)"] --> REPO
```

| Camada / Tecnologia | Versão | Papel no projeto |
|---|---|---|
| **Kotlin** | 2.3.21 | Linguagem principal (100% nativo) |
| **Jetpack Compose + Material 3** | BOM 2026.06.00 | Interface declarativa, gráficos customizados e temas |
| **Room + KSP** | 2.8.4 / 2.3.9 | Banco local com migrações explícitas (`v1` → `v7`) e schemas exportados |
| **SQLCipher** | 4.18.0 | Criptografia do SQLite em repouso (`net.zetetic:sqlcipher-android`) |
| **ML Kit Text Recognition** | 16.0.1 | OCR offline de comprovantes e cupons fiscais |
| **AndroidX Biometric** | 1.1.0 | Bloqueio do app e reautenticação para ações sensíveis |
| **WorkManager** | 2.10.1 | Materialização automática e *catch-up* de recorrências |
| **Navigation Compose** | 2.9.8 | Navegação entre abas, telas secundárias e deep-link interno do widget |
| **GitHub Actions + Dependabot** | CI | Execução automática de `testDebugUnitTest` + `assembleDebug` em push/PR |

**Infraestrutura:** AGP 8.13.2, Gradle 9.3.1, JDK 17+, `compileSdk 37`, `targetSdk 36`, `minSdk 24` (Android 7.0+).

## Segurança e Privacidade

Consulte [SECURITY.md](SECURITY.md) para detalhes completos. Resumo das proteções:
- Banco criptografado com SQLCipher + chave AES-256-GCM no **Android Keystore** (`KeyManager`, *fail-fast*).
- `BiometricPrompt` (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL`) ao abrir o app, após 5 min em background, ao desativar proteção e antes de exportar CSV/PDF.
- `FLAG_SECURE` ativo na janela principal e `android:allowBackup="false"`.
- Sanitização de fórmulas CSV (CWE-1236) e escrita via SAF com modo `"wt"` (sem arquivos temporários em cache e sem resíduos ao sobrescrever).

## Como rodar

**Pré-requisitos:** Android Studio recente (JDK 17+) e emulador/aparelho Android 7.0+ (`minSdk 24`).

```bash
# Clonar o repositório
git clone https://github.com/GabrielHolanda18/Projeto-App-Android.git
cd Projeto-App-Android

# Rodar testes unitários e gerar APK debug
./gradlew testDebugUnitTest assembleDebug

# Instalar no emulador/aparelho conectado
./gradlew installDebug
```

## Estrutura do projeto

```text
.github/
├── workflows/android-ci.yml        # CI: testes unitários + assembleDebug
├── dependabot.yml                  # Atualização semanal de Gradle e Actions
├── PULL_REQUEST_TEMPLATE.md        # Checklist padrão de PR
└── ISSUE_TEMPLATE/                 # Templates de bug e feature

app/src/main/java/br/com/comercio/
├── ComercioApplication.kt          # Inicialização e agendamento do WorkManager
├── MainActivity.kt                 # Setup inicial, BiometricPrompt, tema e intent do widget
├── background/                     # RecurringTransactionWorker, Scheduler e BootReceiver
├── data/
│   ├── export/                     # Exportação CSV (sanitizado) e Relatório Mensal PDF
│   ├── local/database/             # AppDatabase (Room v7 + SQLCipher), Converters e DAOs
│   ├── local/preferences/          # Preferências de segurança, nome e tema
│   ├── local/security/             # KeyManager (AES-256-GCM no Android Keystore)
│   ├── model/                      # Transaction, Recurring, Versions, Exclusions, CategoryBudget
│   ├── ocr/                        # ReceiptOcrScanner (ML Kit offline)
│   └── repository/                 # Repositórios e RepositoryProvider (DI manual)
├── domain/
│   ├── model/                      # Modelos de domínio
│   ├── ocr/                        # ReceiptParser (extração de valor, data e categoria)
│   ├── recurring/                  # Projeções, chaves de período e vigência
│   └── repository/                 # Contratos dos repositórios
└── presentation/
    ├── ComercioApp.kt              # Scaffold, Floating Pill Dock e NavHost
    ├── ComercioTopBar.kt           # Barra superior + botão de privacidade
    ├── navigation/Destination.kt   # Rotas
    ├── theme/                      # Paleta Azul-Noite/Índigo, tipografia e LocalPrivacyMode
    ├── widget/                     # ComercioWidgetProvider, WidgetSummaryStore e WidgetUpdater
    └── ui/features/                # add, dashboard, establishment, history, metrics, recurring

app/src/test/                       # 28 suítes (131 testes unitários)
app/src/androidTest/                # Testes instrumentados (migrações Room e concorrência)
app/schemas/                        # Esquemas exportados do Room (v1 a v7)
```

## Testes e CI

- **Testes unitários:** `./gradlew testDebugUnitTest` — **127 testes em 28 suítes** cobrindo regras financeiras, orçamentos por categoria, parser OCR de recibos brasileiros, formatação de relatório PDF, sanitização CSV, widget com privacidade, recorrências, filtros do extrato e ViewModels.
- **Testes instrumentados:** `./gradlew connectedDebugAndroidTest` — migrações do Room e concorrência de recorrências.
- **CI (GitHub Actions):** roda automaticamente `testDebugUnitTest` e `assembleDebug` em todo `push` na `main` e em todo `pull_request`.

## Decisões técnicas

- **Restrições de versão:** AGP `8.13.2` (não migrar para 9.x enquanto o plugin `kotlin.android` for utilizado), Room `2.8.4` (não migrar para 3.x), `net.zetetic:sqlcipher-android` (carregado via `System.loadLibrary("sqlcipher")`), `lifecycle 2.10.0`.
- **Datas compatíveis com API 24:** uso consistente de `java.util.Calendar` (sem `java.time` para manter `minSdk 24` sem desugaring).
- **Dinheiro em centavos:** persistência em `Long` (`INTEGER`) convertida para `BigDecimal` com até 2 casas decimais.
- **Sem `security-crypto`:** rejeitado por depreciação oficial; criptografia implementada diretamente sobre Android Keystore.
- **DI manual (`RepositoryProvider`):** arquitetura leve sem overhead de Hilt/Koin.

## Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE) para mais detalhes.
