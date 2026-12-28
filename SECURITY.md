# Política de Segurança

## Arquitetura de Segurança do App

O **Finanças (Comercio)** é um aplicativo **100% offline** projetado com defesa em profundidade para dados financeiros locais:

- **Banco criptografado em repouso:** Room + SQLCipher (`net.zetetic:sqlcipher-android`) com passphrase de 32 bytes protegida por chave AES-256-GCM armazenada no **Android Keystore** (`KeyManager`), com comportamento *fail-fast* (sem fallback silencioso).
- **Autenticação local:** `BiometricPrompt` (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL`) ao abrir o app (quando proteção ativa), após 5 minutos de inatividade e como reautenticação obrigatória antes de desativar a proteção ou exportar arquivos (CSV/PDF).
- **Privacidade visual:** `FLAG_SECURE` ativo na `MainActivity` (bloqueia capturas de tela e prévia em apps recentes), `LocalPrivacyMode` para mascarar valores (`R$ ••••`) em todas as telas principais e proteção equivalente no Widget da tela inicial.
- **Exportação segura:** uso exclusivo de Storage Access Framework (`CreateDocument`) com abertura em modo `"wt"` (evita resíduos ao sobrescrever arquivos), sanitização anti-injeção de fórmulas CSV (CWE-1236) e mensagens de erro sem vazamento de URI ou *stacktrace*.
- **Backup bloqueado:** `android:allowBackup="false"` com regras explícitas em `backup_rules.xml` e `data_extraction_rules.xml`.

## Como reportar uma vulnerabilidade

Se você encontrar qualquer falha de segurança neste projeto:

1. **Não** abra uma issue pública expondo detalhes exploráveis.
2. Entre em contato diretamente com o mantenedor pelo perfil do GitHub (`@GabrielHolanda18`) ou use o recurso de *Private Vulnerability Reporting* do repositório, se habilitado.
3. Inclua passos para reprodução, impacto estimado e versão/commit afetado.
