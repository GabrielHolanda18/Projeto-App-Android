## Resumo

<!-- Descreva brevemente o objetivo deste PR e o valor entregue. -->

## O que mudou

- 

## Como testar

```bash
./gradlew testDebugUnitTest assembleDebug
```

## Checklist

- [ ] Testes unitários passando (`./gradlew testDebugUnitTest`)
- [ ] Build debug verde (`./gradlew assembleDebug`)
- [ ] Sem uso de `java.time` (compatível com `minSdk 24` sem desugaring)
- [ ] Valores monetários mascarados quando `LocalPrivacyMode` está ativo
- [ ] Alterações no Room incluem `Migration` explícita e schema exportado em `app/schemas/`
- [ ] Nenhum segredo, token ou dado sensível exposto em logs ou código
