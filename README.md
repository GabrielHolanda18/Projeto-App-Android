# Finanças

App Android de controle de finanças pessoais (entradas, saídas e saldo) em Kotlin + Jetpack Compose. — Controle Financeiro para Pequenos Comércios

Aplicativo **100% offline** para registrar entradas e saídas de dinheiro de forma simples, com todo o histórico guardado com criptografia no próprio celular — nada vai para a internet.

![Kotlin](https://img.shields.io/badge/Kotlin-2.3.21-purple)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-blue)
![minSdk](https://img.shields.io/badge/minSdk-24-green)
![Android](https://img.shields.io/badge/Android-8.13.2-orange)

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

O **Comercio** ajuda donos de pequenos comércios a controlar o caixa: registrar o que entrou (vendas) e o que saiu (compras, contas), acompanhar o fluxo de caixa por mês e consultar o histórico com busca.

**Por que offline?** O comerciante não depende de internet para trabalhar. Tudo fica no aparelho, protegido com criptografia forte (o mesmo padrão usado para dados bancários). Se o celular for roubado ou perdido, os dados não podem ser lidos por terceiros.

O projeto nasceu com regras rígidas de qualidade: código em Kotlin, interface com Material 3, dados criptografados, e nenhuma decisão importante tomada sem antes ser auditada e registrada aqui.

## Funcionalidades

**Já implementado:**
- **Painel Fluxo de Caixa:** abas por mês (Jan..Dez) ou tudo, cards de **Entrada** e **Saída**, gráfico donut **Ganhos vs Despesas** com o **Saldo Atual no centro** (vermelho se negativo, verde se positivo) e lista **Maiores Gastos** — nomes coloridos por categoria, valor em vermelho, com divisórias; barra inferior branca neutra, barra superior centralizada com divisor.
- **Nome do estabelecimento:** engrenagem no topo do painel abre "Meu Negócio" — o nome digitado aparece na barra superior do painel e fica salvo no aparelho.
- **Adicionar lançamento:** registrar entrada ou saída com valor, categoria e descrição; status bar integrada ao cabeçalho, botão fixo na base, seletor segmentado, campos com ícones e categoria inteligente com sugestões/cadastro rápido (com validação e proteção contra toque duplo).
- **Histórico:** lista de lançamentos com busca por categoria/descrição, agrupada por dia com cabeçalhos fixos e sinais +R$ / -R$; cada item permite **editar** (formulário pré-preenchido) ou **excluir** (confirmação).
- **Recorrências:** cadastrar assinaturas mensais, semanais ou anuais com presets de serviços, pausar/excluir e gerar automaticamente os lançamentos no vencimento, sem duplicidade.
- **Criptografia total:** o banco de dados é criptografado no aparelho (SQLCipher) e a chave fica protegida pelo cofre de segurança do Android (Keystore).
- **Exportação CSV pronta:** motor de exportação implementado e testado (a tela que dispara a exportação ainda não existe — ver [Próximas etapas](#próximas-etapas)).

**Ainda não existe** (próximas etapas): tela de exportação, tema escuro, novas entidades (produtos, vendas) e testes instrumentados.

## Tecnologias

| Tecnologia | O que é | Para que serve no app |
|---|---|---|
| **Kotlin** 2.3.21 | Linguagem de programação moderna da JetBrains | Todo o código do app |
| **Jetpack Compose** (Material 3) | Kit de interface gráfica oficial do Android | Telas, botões, formulários |
| **Room** 2.8.4 | Banco de dados local oficial do Android (SQLite) | Guarda os lançamentos no aparelho |
| **SQLCipher** 4.18.0 | Criptografia de banco de dados (padrão bancário) | Impede leitura dos dados sem a chave |
| **Android Keystore** | Cofre de segurança do próprio sistema | Guarda a chave que abre o banco |
| **Navigation Compose** 2.9.8 | Navegação oficial entre telas | Troca entre as 3 abas |
| **JUnit + MockK** | Testes automatizados | Garante que regras importantes não quebrem |

**Versões de infraestrutura:** AGP 8.13.2, Gradle 9.3.1 (wrapper), JDK 17+ (na máquina: Amazon Corretto 25), compileSdk 37, targetSdk 35, minSdk 24 (Android 7.0+).

## Como rodar

**Pré-requisitos:**
- Android Studio (versão recente; usa JDK 17+ embutido)
- Um celular Android (7.0 ou superior) com depuração USB ativada, **ou** um emulador criado no Android Studio (ex.: Pixel 8, imagem "API 35")

**Passos:**
1. Abra o projeto no Android Studio (File → Open → selecione a pasta do projeto).
2. Rode **Sync Project with Gradle Files** (o botão do elefante 🐘 ou File → Sync).
3. Clique em **Run** (▶ verde), escolha o aparelho/emulador e aguarde instalar.
4. Pronto: o app abre com 3 abas (Início, Adicionar, Histórico) na parte de baixo.

**Atalho pelo terminal** (opcional, exige JDK 17+ no PATH):
```
./gradlew assembleDebug        # gera o APK de teste
./gradlew testDebugUnitTest    # roda os testes
```

## Estrutura do projeto

```
app/src/main/java/br/com/comercio/
├── ComercioApplication.kt      # Ponto de partida do app
├── MainActivity.kt             # Tela raiz (configura o tema)
├── data/                       # Camada de dados
│   ├── local/database/         #   Banco de dados (Room + SQLCipher), DAOs e conversores
│   ├── local/security/         #   KeyManager: guarda a chave no cofre do Android
│   ├── model/                  #   Entidade "Transação" (entrada/saída)
│   ├── export/                 #   Motor de exportação CSV (com proteção anti-fraude)
│   └── repository/             #   Ponte entre banco e telas (e a fábrica de dependências)
├── domain/repository/          # Regras de negócio em formato de "contrato"
└── presentation/               # Camada visual
    ├── ComercioApp.kt          #   Estrutura geral (barras superior/inferior + navegação)
    ├── theme/                  #   Cores e estilo (verde-comércio)
    ├── navigation/             #   Definição das rotas (Início/Adicionar/Histórico)
    └── ui/features/            #   Telas: dashboard, adicionar, histórico
        └── (cada tela = Rota + Tela + ViewModel)

app/src/test/                   # Testes unitários (28 no total)
app/schemas/                    # Esquema do banco (gerado automaticamente — versionar!)
```

**Padrão das telas:** cada tela é dividida em 3 camadas — `Route` (liga a tela ao ViewModel), `Screen` (só desenha o que recebe) e `ViewModel` (cuida da lógica). Isso mantém o código simples de testar e de alterar.

## Testes

```
./gradlew testDebugUnitTest
```

Os 28 testes cobrem:
- **Sanitização CSV** (10 testes): impede que um texto digitado pelo usuário vire uma fórmula executável ao abrir no Excel (vulnerabilidade conhecida como CWE-1236) — ex.: valores começando com `=`, `+`, `-` ou `@` são neutralizados.
- **Tela de adicionar** (6 testes): happy path (insere exatamente 1 transação), 3 bordas de validação (valor inválido, valor não-positivo, categoria vazia), descrição opcional aceita em branco e prova de que clicar duas vezes no botão salvar **não duplica** a transação.
- **Nome do estabelecimento** (3 testes): o campo começa com o nome salvo, salvar grava o nome sem espaços extras e um nome em branco é rejeitado sem chamar o repositório.
- **Edição de lançamento** (2 testes): atualizar preserva id/timestamp e uma edição com id inexistente nunca insere uma nova transação.
- **Recorrências** (7 testes): validação do formulário e cálculo de vencimentos mensal, semanal e anual, incluindo último dia de meses curtos.

## Decisões técnicas (leia antes de mexer no código)

Este projeto tem regras rígidas decididas e verificadas em fontes oficiais. **Não reverta sem motivo forte.**

**Regras de qualidade:**
- Kotlin nativo (sem Flutter/React Native); sem código comentado; arquivos com menos de ~150 linhas.
- *Fail-fast*: erros de segurança/consistência nunca têm "fallback silencioso" — o app para e mostra o erro.
- Sem APIs deprecadas (`androidx.security:security-crypto` foi **rejeitado** — deprecado oficialmente desde jul/2025; usamos o Keystore direto).
- Mudanças cirúrgicas: alterar apenas o necessário, sem "melhorar" código adjacente.

**Restrições de versão (verificadas em fontes oficiais):**
- **AGP 8.13.2 — nunca 9.x.** O AGP 9 remove o plugin `org.jetbrains.kotlin.android` que usamos. A linha 8.x do AGP termina no 8.13 (não existe 8.14).
- **Gradle 9.3.1** (wrapper versionado; nota: o README antigo dizia 8.14.3, mas o wrapper sempre foi 9.3.1 — o documento estava errado, não o código). **KSP 2.3.9** (exige AGP ≥ 8.10).
- **Room 2.8.4 — nunca Room 3.x** (mudou de pacote, perdeu recursos que usamos).
- **SQLCipher**: sempre o artefato `net.zetetic:sqlcipher-android` (o `android-database-sqlcipher` está descontinuado desde 2023).
- **lifecycle 2.10.0** (2.11.0 exige AGP 9.1+ — já testado e rejeitado).
- **compileSdk 37 / targetSdk 35**: o aviso do AGP sobre o compileSdk 37 é suprimido de propósito (`android.suppressUnsupportedCompileSdk=37.0` no `gradle.properties`).
- Todas as versões vivem **só** no `gradle/libs.versions.toml` (Version Catalog) e são usadas via `libs.xxx` nos arquivos de build.

**Regras de segurança:**
- SQLCipher 4.x **não carrega a biblioteca nativa sozinho**: `System.loadLibrary("sqlcipher")` é obrigatório (feito em `AppDatabase.build()`).
- Toda operação de chave passa pelo `KeyManager` (chave AES-256 no Keystore + passphrase do banco cifrada com ela).
- `Context` nunca em campo estático; nenhum segredo em logs.

**Outras decisões:**
- Datas com `java.util.Calendar` — **nunca** `java.time` (minSdk 24 sem desugaring).
- Sem Hilt/Koin — injeção de dependência manual e simples (`RepositoryProvider`).
- ViewModels criados com `viewModelFactory` + `APPLICATION_KEY`.
- Coroutines: **nunca engolir cancelamento** (`CancellationException` deve ser relançada; cuidado com `runCatching`).
- Estado de guarda (ex.: "salvando") é setado **antes** de disparar a coroutine.
- Ao adicionar libs androidx: conferir o `aar-metadata.properties` da versão (campos `minAndroidGradlePluginVersion`/`minCompileSdk`) **antes** de fixar a versão.

## Limitações conhecidas

Aceitas de propósito nesta fase (não são bugs):
- O mês selecionado no painel volta ao mês corrente ao reabrir o app (a seleção não persiste entre sessões).
- O formulário de valor não aceita ponto de milhar ("1.234,56" é rejeitado; "1234,56" é aceito).
- Soma do banco usa ponto flutuante (erro de ~1e-12; centavos corretos na prática).
- Mensagens de validação estão no código (não no arquivo de textos do Android).
- Detecção de "disco cheio" na exportação é por mensagem do sistema ("No space").
- `allowBackup=true` no manifesto: restaurar o app em outro aparelho restauraria o banco criptografado **sem** a chave do Keystore — avaliar `dataExtractionRules` no futuro.

## Próximas etapas

1. Tela de exportação (botão que chama o motor CSV já pronto).
2. Tema escuro (hoje só o claro).
3. Novas entidades (produtos, vendas).
4. Testes instrumentados (rodando em aparelho/emulador).

## Como verificar se está tudo funcionando

1. **Sync** no Android Studio sem erros.
2. `./gradlew :app:assembleDebug` gera o APK.
3. **Teste de ponta a ponta**: rodar no aparelho/emulador; navegar pelas 3 abas; adicionar 1 entrada e 1 saída; conferir painel (abas de mês, Entrada/Saída, donut com o Saldo Atual no centro), mensagem de sucesso, histórico com busca, edição e exclusão de um lançamento.
4. `./gradlew testDebugUnitTest` — todos os 28 testes verdes.

---

*Projeto privado. Documentação mantida junto ao código — atualize este arquivo ao tomar novas decisões.*
