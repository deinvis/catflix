# Instruções para agentes de IA — Catflix

Leia o `README.md` antes de modificar qualquer coisa. A regra principal está lá e vale sempre:

## Regra de versão (obrigatória)

**Toda modificação neste projeto deve incrementar a versão do app**, sem exceção:

1. Em `app/build.gradle.kts` (`defaultConfig`): `versionCode` **+1** sempre; `versionName` sobe o último número em correções/ajustes de forma contínua até 999 (ex.: `0.3.9` → `0.3.10` ... `0.3.999`), o do meio em recursos novos, o primeiro só em mudanças grandes.
2. Registre a mudança no topo do `CHANGELOG.md` com a nova versão.
3. Atualize o `README.md` se a mudança afetar o que está descrito nele.
4. A atualização é publicada como Release em https://github.com/deinvis/catflix com tag `v<versionName>` e o APK anexado — é de lá que a tela **Configurações → Sobre → Atualizações do app** atualiza automaticamente.
5. Nunca reutilize versão já publicada nem diminua `versionCode`/`versionName`.

## Segredos

Nunca commite `google-services.json`, `client_secret_*.json`, `local.properties`, keystores (`.jks`/`.keystore`) nem senhas/tokens. Eles estão no `.gitignore` — mantenha assim.