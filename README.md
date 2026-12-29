# 🐱 Catflix

App Android para descobrir e assistir **filmes, séries e anime**, com visual escuro estilo vidro (Obsidian Glass), catálogos ricos e player próprio.

> Versão atual: **0.3.3** (versionCode 24)

> O Catflix é um fork/derivado do [Euthopiar](https://github.com/TheARCreactorGUY/Euthopiar), de TheARCreactorGUY, rebatizado e mantido por [@deinvis](https://github.com/deinvis). Todo o crédito do projeto original é do autor dele.

## ⬇️ Download e atualizações

- **APK mais recente:** https://github.com/deinvis/catflix/releases/latest
- **Todas as versões:** https://github.com/deinvis/catflix/releases
- **Atualização automática:** dentro do app, em **Configurações → Sobre → Atualizações do app**. O app consulta as Releases deste repositório (`deinvis/catflix`), compara a tag da release (ex.: `v1.9.10`) com a versão instalada e, havendo versão nova, baixa o `.apk` anexado à release e abre o instalador.

## ✨ Recursos

- 🏠 Home editorial com hero carousel, Top 10 e “Continuar assistindo”
- 📡 TV ao vivo com guia de programação, mini player fixo, layout adaptado para celular em pé/deitado e player expandido
- 🔍 Busca inteligente em filmes, séries e anime, com filtros
- 🎞️ Detalhes ricos: notas IMDb/Rotten Tomatoes, elenco, trailers e personalização de capa/banner pelo botão de pincel
- ▶️ Player VOD com opções sempre visíveis, PiP e upscaling na barra inferior, Estatísticas para Nerds e sincronização automática de legendas pelo áudio
- 🔌 Plugins Nuvio e addons Stremio configuráveis pelo usuário
- 📦 Integração Harbor Community & Addons.net: suporte a addons de conteúdo direto do app, incluindo repositórios do Harbor Community e Addons.net. Os addons são sincronizados com a conta do usuário quando logado.
- 🧩 Nuvio Plugin Library na loja de addons: aba **Nuvio Plugins** com o catálogo comunitário de provedores JavaScript de https://nuvio-plugin-library.vercel.app/, filtrável por tags de idioma (incluindo PT-BR) e com instalação de repositórios ou scrapers individuais.
- ☁️ Login com Google e sincronização (histórico, listas e configurações), além de Trakt/Simkl
- 📥 Downloads para assistir offline
- 🌍 Interface em português (BR), inglês, espanhol e francês — com português (BR) como padrão
- 📺 Suporte a Android TV / Google TV
- 👁️ **Estado "Assistindo" derivado:** o botão "Marcar como assistido" agora tem 3 estados (não assistido / assistindo / já assistido) baseados no progresso de playback, sem gravar "WATCHING" na watchlist. Série ganha "assistindo" automaticamente ao ter episódio assistido; clique no botão completa o restante. Filmes apenas alternam entre assistido/não assistido. O ícone do botão é um olho ( Eye Off / Eye / Eye Filled).
- 📋 **Watchlist ("Minha lista") simplificada:** a categoria "Assistindo" foi removida. Agora exibe apenas "Quero ver" (toggle) e "Adicionar a uma playlist". Tocar no item já selecionado remove-o da lista.
- 🛡️ **Hero banner sem tique indevido:** títulos já assistidos deixam de aparecer marcados no herobanner por conta do estado derivado ser baseado apenas no histórico de playback.

## 🛠️ Compilar do código-fonte

Requisitos: Android Studio (estável mais recente), JDK 17+ e Android SDK (API 35/36).

```bash
git clone https://github.com/deinvis/catflix.git
cd catflix
./gradlew assembleDebug
```

O APK sai em `app/build/outputs/apk/debug/`. Para o login com Google funcionar num build seu, é preciso o seu próprio projeto no Firebase/Google Cloud, com o SHA-1 da sua chave cadastrado e o `google-services.json` em `app/` (esse arquivo **não** vai para o repositório).

## ⚠️ Aviso

O Catflix **não hospeda, armazena nem distribui** nenhum conteúdo de mídia. Streams e metadados vêm de plugins/serviços de terceiros configurados pelo usuário. Respeite as leis de direitos autorais da sua jurisdição.

---

## 🤖 Regra obrigatória para agentes de IA (e humanos também)

> **Toda modificação neste projeto deve incrementar a versão do app.** Sem exceção.

Se você é um agente de IA (ou uma pessoa) lendo este README antes de modificar o código, siga esta regra em **toda** alteração, por menor que seja:

1. **Incremente a versão** em `app/build.gradle.kts`, dentro de `defaultConfig`:
   - `versionCode`: **+1** sempre (ex.: `27` → `28`).
   - `versionName`: incremente o último número para correções/ajustes de forma contínua até 99 (ex.: `0.3.9` → `0.3.10` ... `0.3.99`); o número do meio para recursos novos; o primeiro número só para mudanças grandes/incompatíveis. **A série `1.x` está reservada para a versão FINAL** — builds de desenvolvimento publicados agora usam `0.x`.
2. **Registre a mudança** no topo do `CHANGELOG.md`, com o novo número de versão e um resumo do que mudou.
3. **Atualize este README** se a mudança afetar recursos, instalação ou comportamento descrito aqui.
4. **Publique a atualização** criando uma Release neste repositório com a tag `v<versionName>` (ex.: `v0.9.1`) e o **APK anexado** — é dessa release que a tela **Configurações → Sobre → Atualizações do app** baixa a atualização automática. Release sem APK anexado quebra a atualização dentro do app.
5. Nunca reutilize um número de versão já publicado e nunca diminua `versionCode`. Ao migrar de uma série antiga (ex.: `1.9.x`) para a atual (`0.x`), mantenha o `versionCode` sempre crescente.

Motivo: o atualizador automático do app compara a versão instalada com a tag da última release do GitHub. Se o código mudar sem a versão subir, ninguém recebe a atualização — e dois builds diferentes com o mesmo número viram uma bagunça impossível de diagnosticar.
