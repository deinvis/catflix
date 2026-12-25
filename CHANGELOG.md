## Catflix v1.0.27

- **Hero — botão principal:** rótulos longos ("Ver de novo", "Retomar S01 E02") não são mais truncados com "Ver de...". O texto é medido em tempo real e a fonte só encolhe o necessário (piso de 70% do tamanho nominal), com ícone e rótulo sempre centralizados.
- **Barra inferior — avatar do perfil:** o círculo do avatar aumentou de 46dp/50dp para 52dp/54dp (altura compacta/normal).
- versionCode `58` → `59`, versionName `1.0.26` → `1.0.27`.

---

## Catflix v1.0.26

- **CI/CD:** o workflow **Build e Release Android** voltou a funcionar. A causa da falha era o `android-actions/setup-android@v3`, que executava `sdkmanager tools` — pacote que não existe mais no SDK atual — e abortava o job com `Failed to find package 'tools'`. O pipeline agora usa o Android SDK já presente no runner e instala só o necessário (`platform-tools`, `platforms;android-36`, `build-tools;35.0.0`).
- **CI/CD - actions atualizadas:** `actions/checkout@v4` → `@v5` e `actions/setup-java@v4` → `@v5`, eliminando os avisos de deprecação do Node 20.
- **CI/CD - publicação:** nova etapa de verificação que falha cedo se o APK esperado não existir, `fail_on_unmatched_files: true` na publicação e `concurrency` por tag para não haver duas publicações simultâneas da mesma versão.
- versionCode `57` → `58`, versionName `1.0.25` → `1.0.26`.

---

## Catflix v1.0.25

- **Idiomas:** o app agora traz apenas **Português (Brasil), English, Español e Français**. As traduções de hindi, árabe, turco e indonésio foram removidas (`values-hi`, `values-ar`, `values-tr`, `values-id`) e o `locales_config.xml` foi reduzido a `en`, `es`, `pt-BR` e `fr`.
- **Idioma padrão:** brasileiro português é o padrão fixo. A opção "Padrão do sistema" saiu do seletor e qualquer tag vazia, desconhecida ou aposentada cai em `pt-BR`.
- **Catálogos de região:** removidos os presets **Turquia, Árabe/MENA e Indonésia** (`ContentRegionPreset`, mediador de metadados, Configurações e onboarding). No onboarding a aba passou a se chamar **Americas** e no app de configurações os grupos viraram **Americas** e **Europe**.
- **Detalhes — download:** o botão ao lado de "Assistir" é **circular e branco** (vidro pérola claro) com ícone escuro.
- **Detalhes — ações:** ordem **Minha lista → Assistido → Favoritar**.
- **Detalhes — alias de título:** exibido em itálico o título no **idioma original** e em **inglês**, quando diferentes entre si e do título principal, em todos os presets de layout (herói, MONOGRAPH, POSTER_LEDGER, SCREENING_ROOM e Classic).
- **Home — Minha lista:** a prateleira agora mostra só **Para ver** e **Assistindo**, dividida em **"Sua lista de séries"** e **"Sua lista de filmes"**.
- **i18n:** traduzidos `library_status_planned`/`library_status_watching`/`library_status_watched` ("Para ver"/"Assistindo"/"Assistido") e a nova `library_marked_watched_partial` em pt-BR, es e fr.
- **i18n - cobertura:** `values-es` e `values-fr` agora cobrem **todas** as 1.403 chaves traduzíveis do app (antes 878), incluindo as 519 `ui_*` de menus, player, detalhes, Configurações, addons e doações; o pt-BR recebeu as chaves restantes de home/biblioteca.
- **i18n - porcentagens:** `100%` e `80%` passaram a usar o escape nativo `%%` nos 4 idiomas, mantendo a paridade de format specifiers exigida pelos testes.
- versionCode `56` → `57`, versionName `1.0.24` → `1.0.25`.

---

## Catflix v1.0.23

- **Detalhes — download:** o botão ao lado de "Assistir" agora é **circular e branco** (vidro pérola claro) com ícone escuro, mantendo os estados de progresso, pausa e concluído.
- **Detalhes — ordem das ações:** a fileira agora é **Minha lista → Assistido → Favoritar**.
- **i18n:** traduzidos os rótulos que apareciam em inglês no seletor de lista em pt-BR (`Para ver`, `Assistindo`, `Assistido`).
- versionCode `54` → `55`, versionName `1.0.22` → `1.0.23`.

---

## Catflix v1.0.22

- **Detalhes — ajustes de topo/ações:** removida a lupa do topo-direita; ícone de TV trocado pelo ícone padrão de Cast; botão de download (ao lado do Assistir) ajustado para formato quadrado.

---

## Catflix v1.0.21

- **Detalhes — topo e ações:** Voltar passou para o topo-esquerda e **Compartilhar/TV** para o topo-direita (tablet e celular). Download virou ícone ao lado do botão Assistir (com estado de progresso/pausa/retomar). A fileira de ações ficou com **Minha lista, Favoritar e Assistido** (toggle do título: filme marca/desmarca concluído; série marca todos os episódios via fluxo existente).
- **Minha lista (sheet):** categoria “Concluído” removida do seletor (o concluído fica no botão Assistido). O menu de episódio mantém “Marcar como assistido”.
- **Salvos/séries:** aviso quando a conclusão da série é parcial/offline (sincroniza o restante ao voltar a ficar online).
- **i18n:** strings novas/localizadas (pt-BR, es, fr, tr, ar, hi, id) e rótulos hardcoded do sheet/lista substituídos por recursos.
- versionCode `52` → `53`, versionName `1.0.20` → `1.0.21`.

---

## Catflix v1.0.19

- **Correção da Action de SDK no Workflow (`release.yml`):** Substituída a action inexistente `subosito/android-action` pela action oficial `android-actions/setup-android@v3`, corrigindo a falha de resolução no GitHub Actions.
- versionCode `50` → `51`, versionName `1.0.18` → `1.0.19`.

---

## Catflix v1.0.18

- **Configuração do Android SDK no GitHub Actions (`release.yml`):** Adicionada a action `subosito/android-action` para instalar automaticamente o SDK do Android nos servidores do GitHub, resolvendo a falha de compilação em nuvem.
- versionCode `49` → `50`, versionName `1.0.17` → `1.0.18`.

---

## Catflix v1.0.17

- **Ajuste Definitivo no Workflow de Release (`release.yml`):** Configurado `fail_on_unmatched_files: true` e path direto do APK de debug para garantir 100% de confiabilidade no upload automático de arquivos nas releases do GitHub.
- versionCode `48` → `49`, versionName `1.0.16` → `1.0.17`.

---

## Catflix v1.0.16

- **Correção no Workflow de Release (`release.yml`):** Adicionado parâmetro explícito `tag_name` para garantir que o GitHub Actions anexe o APK corretamente na release correspondente.
- versionCode `47` → `48`, versionName `1.0.15` → `1.0.16`.

---

## Catflix v1.0.15

- **Paginação Completa na Watchlist do Trakt:** Implementada paginação em loop (`page = 1` até `50`, `limit = 250`) também no carregamento da Watchlist do Trakt, garantindo sincronização integral de listas longas.
- **Automação de Release aprimorada (`release.yml`):** Atualizado o workflow do GitHub Actions para gerar e nomear corretamente os APKs com a versão da release.
- versionCode `46` → `47`, versionName `1.0.14` → `1.0.15`.

---

## Catflix v1.0.14

- **Paginação Completa no Histórico do Trakt:** Implementada paginação em loop (`page = 1` até `50`) na importação de histórico do Trakt, garantindo que centenas ou milhares de itens assistidos sejam baixados integralmente (em vez de limitar aos primeiros 100 itens).
- versionCode `45` → `46`, versionName `1.0.13` → `1.0.14`.

---

## Catflix v1.0.13

- **Resiliência de Pull de Histórico (Trakt & Simkl):** Removida a obrigatoriedade de cache prévio de imagem/pôster ao puxar itens assistidos remotos do Trakt e Simkl, garantindo que todo o histórico de assistidos e favoritos seja importado imediatamente sem saltar itens.
- versionCode `44` → `45`, versionName `1.0.12` → `1.0.13`.

---

## Catflix v1.0.12

- **Botão de Favorito na Página de Detalhes:** Adicionada a opção de alternar **Favorito** diretamente na folha de ações da Lista/Watchlist na página de detalhes de mídia, com sincronização automática com a biblioteca e preferências.
- **Hardening de Sincronização Trakt (v1.9.8):** Incorporadas melhorias de paginação, tratamento de autenticação expirada, guardas de refresh de token de uso único e serialização de sincronização concorrente.
- versionCode `43` → `44`, versionName `1.0.11` → `1.0.12`.

---

## Catflix v1.0.5

- **Ajuste Fino de Redirect URI no Trakt.tv:** Restaurada a barra final `/` na URL de autorização (`https://thearcreactorguy.github.io/Euthopiar/auth/trakt/`) para bater exatamente com a URI cadastrada no aplicativo oficial do Trakt e eliminar o erro `invalid_redirect`.
- versionCode `36` → `37`, versionName `1.0.4` → `1.0.5`.

---

## Catflix v1.0.4

- **Atualização de Esquema Deep Link (Simkl & Trakt):** Atualizado o esquema de deep link e URI de redirecionamento de autorização do Simkl para `catflix://auth/simkl` (mantendo compatibilidade com `euthopiar://` no AndroidManifest).
- versionCode `35` → `36`, versionName `1.0.3` → `1.0.4`.

---

## Catflix v1.0.3

- **Correção de Autenticação do Trakt.tv:** Corrigido o `redirect_uri` de autorização do Trakt (removida barra final extra que causava o erro `invalid_redirect`), permitindo login direto e tranquilo via navegador.
- versionCode `34` → `35`, versionName `1.0.2` → `1.0.3`.

---

## Catflix v1.0.2

- **Simkl Client ID configurado:** Adicionada a chave de API do Simkl (`f4ac5a33...`) ao projeto e em `local.properties` para integração completa de rastreamento com o Simkl.
- versionCode `33` → `34`, versionName `1.0.1` → `1.0.2`.

---

## Catflix v1.0.1

- **Brasil em Populares e Pré-seleção no Onboarding:** Adicionado **Brasil** na aba "Populares" na tela de seleção de regiões ("O que você assiste?") e configurado **Global** e **Brasil** como pré-selecionados por padrão no topo.
- **Correção Ortográfica e Traduções:** Corrigido "Brazil" (com Z) para **"Brasil"** (com S) e revisadas traduções da página em português.
- versionCode `32` → `33`, versionName `1.0.0` → `1.0.1`.

---

## Catflix v1.0.0

- **Versão Estável Inicial (v1.0.0):** Marco oficial de lançamento da versão 1.0.0 do Catflix. A partir daqui, as próximas atualizações seguirão incrementando a partir desta base.
- versionCode `31` → `32`, versionName `1.9.12` → `1.0.0`.

---

## Catflix v1.9.12

- **Nome do Projeto Atualizado:** alterado o nome do projeto raiz em `settings.gradle.kts` e nas configurações do Android Studio (`.idea/.name`) de "Euthopiar" para "Catflix".
- versionCode `30` → `31`, versionName `1.9.11` → `1.9.12`.

---

## Catflix v1.9.11

- **Trakt Client ID configurado:** adicionado o Trakt Client ID `QmIq1HpwFO-kRpthCv6rjJAwvcPZqiSiOY85yJWkrjQ` como padrão na integração do Trakt.
- versionCode `29` → `30`, versionName `0.9.0` → `1.9.11`.

---

## Catflix v0.9.0

- **Numeração reiniciada na série `0.x`:** o app entra em fase de pré-final. A linha `1.x` fica reservada para a versão **FINAL**. Não reutilize versões `1.x` antigas ao publicar builds `0.x`.
- **Login com Google consertado de verdade:** o projeto Google Cloud `catflix-b4b1d` agora tem o **OAuth client Android** (`client_type: 1`) para `com.catflix` com o SHA-1 de debug registrado. O `google-services.json` passou a incluir esse client.
- **Erros de configuração deixaram de aparecer como "Sign in cancelled":** quando o Google rejeita o app (`UNREGISTERED_ON_API_CONSOLE`, `DEVELOPER_ERROR`, status 10/16), o app mostra uma mensagem acionável explicando que falta o OAuth client Android.
- **Atualizações apontam para o repositório do Catflix:** o updater consulta `deinvis/catflix` (não mais o repositório do Euthopiar).
- versionCode `28` → `29`, versionName `1.9.10` → `0.9.0`.

---

## Catflix v1.9.10

- **Atualizações automáticas pelo GitHub do Catflix:** a tela Configurações → Sobre → Atualizações do app agora consulta as Releases de https://github.com/deinvis/catflix (antes apontava para o repositório do Euthopiar) e baixa o APK anexado à release mais nova.
- **README reescrito** como Catflix, com crédito ao projeto original Euthopiar e a regra obrigatória para agentes de IA/humanos: toda modificação incrementa `versionCode` (+1) e `versionName`, registra no CHANGELOG e publica release com tag `v<versionName>` + APK anexado.
- Adicionados `AGENTS.md` (mesma regra, para agentes) e `.gitignore` (builds, `local.properties`, `google-services.json`, `client_secret_*.json` e keystores fora do repositório).
- versionCode `27` → `28`, versionName `1.9.9` → `1.9.10`.

---

## Euthopiar Mobile v1.9.9

Quick hotfix addressing a touch-freeze regression introduced in `v1.9.8`.

### Fixes
- **Media Details freeze when changing seasons:** Fixed `SeasonSheet` not calling `onDismiss()` after selecting a season inside `EuthopiarSlideUpSheet`, which left an invisible full-screen scrim mounted over Media Details intercepting all taps and scrolls.
- **Profile Studio → Gift Box return freeze:** Fixed the same missing `onDismiss()` inside `ProfileStudioSheet`'s `onExploreGiftBox` action so returning from Gift Box never leaves an invisible overlay blocking touches.
- **Developer safeguard:** Documented `EuthopiarSlideUpSheetScope.dismiss` contract to prevent future omitted `onDismiss()` callbacks.

### Verification
- `:app:assembleDebug` and R8-minified signed release build verified cleanly with zero changes to app icon Vault gating or protected bridges.
- Drop-in upgrade from `v1.9.8` (versionCode `26` → `27`) using the same release signing key.
---

## What's New in Euthopiar v1.9.7

### Full Home Screen Localization & Arabic RTL Polish (Fixes #52)
- Localized all Home Screen catalog headings, subtitles, section eyebrows, and all 24 regional discovery presets across all 8 app languages (English, Arabic, Spanish, French, Hindi, Indonesian, Portuguese (BR), and Turkish).
- Translated remaining Home Screen labels including Hero metadata chips, **In Cinemas** / **Coming Soon** badges, and **Continue Watching** controls and dialogs.
- Mirrored Hero contrast scrims and Top 10 card shadows for clean right-to-left (RTL) presentation in Arabic.

### Typography Library & Catalog Rail Overhaul
- Added **Settings → Appearance → Typography** with built-in font presets (defaulting to **Device System**) and custom `.ttf` / `.otf` font file import.
- Unified typography tokens across Search, Library, Plugins, Repositories, and Video Player HUD so every screen respects your selected font.
- Refined vertical catalog rail cards with the Split Ledger layout (2-line titles paired with stacked IMDb badge & score) and responsive phone-width scaling for consistent proportions across devices.

### Smarter Typo-Tolerant Search & Faster Metadata
- Added typo-tolerant fuzzy matching and instant suggestions in Search so misspelled movie and series titles still find the right result.
- Improved Nuvio/addon metadata routing and disk-cached deferred extras for faster Details & Cast loads with far fewer background network calls.

### Help & Feedback Hub, Crash Reporting & Supporter Refresh
- Added **Settings → Help & Feedback** to submit bug reports, feature requests, and private support tickets (with in-app ticket reply tracking).
- Added privacy-sanitized automatic crash reporting to catch and diagnose issues faster.
- Updated Supporter Tiers, **Member Plus**, and Gift Box / Supporters Wall experiences across Buy Me a Coffee, Ko-fi, and GitHub Sponsors.

### Stability & ART Verification Hardening
- Refactored 23 complex Compose screens to stay safely below Android's 256-register DEX ceiling, permanently eliminating `VerifyError` crashes in Onboarding, Media Details, Supporters Wall, Gift Box, Plugins, Search, and Settings.
---

## What's New in Euthopiar v1.9.5

### Playback Progress & Sync Reliability (Issue #47)
- **Non-seekable & short-clip protection:** Switching to non-seekable or range-failing cloud sources, or hitting short notice clips, can no longer overwrite saved progress, mark items completed early, fire false Trakt/Simkl scrobbles, or skip episodes.
- **Timeline-aware resume handling:** Shorter alternate cuts clamp safely and require confirmed continuous playback before marking an episode complete; cold resumes keep a gentle safety buffer without drifting backwards.
- **Accurate cross-device & multi-profile sync:** Fixed profile progress isolation so secondary profiles no longer read the default profile's playback state, stopped episode-order rollbacks across Supabase/Trakt/Simkl, preserved legitimate rewatches, and serialized Continue Watching clear & Undo updates so cleared shows stay cleared.
- **Player & download fixes:** Fixed frozen position recovery during quality/server switches, prevented PiP dismissal background drift, resolved duplicate exit saves, and fixed Best Source downloads running slower than normal sources.

### Media Details & Episode Experience
- **4 selectable layouts:** Switch between Media Details styles right from Appearance settings, with refined backdrop framing, seamless non-AMOLED edges, and smart sticky-header fade timing.
- **Liquid-glass hold-to-search back button:** Repositioned to the top-right with smooth fluid expansion into a compact search box on long press.
- **Cast dialog & Trailers rail:** Tap any cast member to view their bio and previous titles with posters; trailers now live in their own consistent rail with clean thumbnails.
- **Episode shelf redesign:** Switch smoothly between horizontal and vertical episode layouts at 60fps with season posters, IMDb badges, episode summaries, watch progress bars, and redesigned multi-episode download and 3-dot menus.
- **Visual & metadata polish:** Added IMDb yellow badges, studio/OTT availability badges, reusable in-tab metadata caching, redesigned More Like This cards with content logos and AI Recommender CTA, and refreshed compact typography with Oswald.

### Supporter Showcase, Navigation & New App Icon
- **Creator Gift Box redesign:** Redesigned "Instant View" showcase and unwrap experience matching Euthopiar's glass system.
- **Supporters Wall redesign:** "Final Reel" credits showcase with Google profile photos for supporters alongside Ko-fi, Buy Me a Coffee, and GitHub Sponsors tags.
- **Navbar & quick profile switch:** Slightly larger floating navbar and profile button; long-press the profile circle to open the quick profile switcher.
- **New monochrome Play+E app icon:** Crisp continuous superellipse icon with refined adaptive layers across all Android launcher shapes.

### Unified Support Dialog & Payment Verification
- **Fixed-height glass support dialog:** Merged the support reminder and provider chooser into one consistent glass dialog that matches your selected glass mode (**Liquid Glass**, **Frosted Glass**, or **Blur off**) and **AMOLED** theme.
- **Verified payment method badges:** Displays accurate payment methods on each option (Ko-fi, Buy Me a Coffee including Link, and GitHub Sponsors), plus an inline dual-QR drawer.
- **Automatic payment confirmation:** Checks for confirmed support automatically when returning from checkout, with clear loading, success, and recovery states plus inline receipt ID linking.
- **6-hour supporter-aware reminder:** Reduced reminder cooldown to 6 hours and automatically hides it for active supporters.
---

# Euthopiar Mobile v1.9.2

## ✨ New Features
- Private supporter vault delivery, Aurora Supporters Wall, and 2h sliding player brightness
- Add AI Discover recommender, caption studio, 8-language RTL localization, 5-step onboarding, editorial home redesign, local video seeking, and Nuvio-first metadata
- Fix playback audio ducking, 2x gesture/pill, episode panel motion, enter-only smart search, and persistent metadata caching
- Viscoelastic liquid glass, cinema episode carousel, HW/SW decoder, catalog regions, and animated pixel avatars
- Creator cosmetics overhaul, BMAC tiers, preview UI and supporters wall
- V1.6.0 stability, TV Connect v2, Anime tab & search fixes
- Apple Liquid Glass and Frosted Haze overhaul, 12-pair tab transitions, and plugin runtime metadata
- Cloud & tracker sync overhaul, TV companion handoff, smart auto-cache, and P2P stream control
- Cloud add-on sync, Supabase free-tier limits, P2P preflight & repo rebranding

## 🐛 Bug Fixes & Stability
- Unwrap localized Activity context for auto-landscape orientation, immersive bars, PiP, and brightness gestures
- Restore navbar liquid glass and replace ignition line glass shader with active hardware shimmer
- Fix v1.7.0 startup crashes, ignition lag, Samsung Google auth, and avatar size bloat
- Eliminate startup & poster/metadata loading stalls and harden DiskLruCache safety

## 🔧 Improvements & Polish
- Add v1.7.0 release banner
- Refine v1.4.0 release banner image
- Add v1.4.0 release banner screenshot
- Remove specific plugin manifest URL and generalize plugin architecture
- Update repository link in PRIVACY.md to Euthopiar
- Add Trakt disclaimer notice to README and fix repository URLs in PRIVACY.md
---

### What's Fixed in Euthopiar v1.9.1

**Video Player Hotfix**
- Fixed a v1.9.0 regression where opening the video player kept the screen in portrait instead of automatically switching to immersive landscape (also restoring system bar hiding, keep-screen-on, and PiP action controls).
- Fixed left-side vertical swipe brightness controls inside the player.
- Improved instant landscape screen configuration syncing across all 8 in-app languages.
---

### What's New in Euthopiar v1.9.0

**Discover — Interactive AI Movie & Series Recommender**
- Added a dedicated **Discover** tab right on the bottom navigation bar powered by your own free Google AI Studio API key, with guided setup and automatic free-tier model detection.
- Explore recommendations through animated **Sakura** and **Winter** canopies with gentle wind physics, hanging cinema cards, mood/era/tone controls, and **"Similar to"** matching directly from any movie or series page.

**Caption Style, Animation & Placement Studio**
- Customize captions live while watching (via the in-player **Subtitles → Style & Place** tab) or from **Settings → Playback** with an interactive preview stage and animation replay button.
- Includes 5 one-tap presets (`Cinema`, `Netflix`, `Apple Glass`, `Anime Crisp`, `High Contrast`), 4 font styles, Bold toggle, 6 cinema text colors, vector Crisp Outline / Soft Shadow / Soft Glow edges, Dark Pill / Glass Pill / Solid Box backdrops with adjustable opacity, and 6 smooth GPU cue animations (`Off`, `Soft Fade`, `Slide Up`, `Soft Pop`, `Cinema Focus`, `Smooth Wipe`).
- Place captions anywhere with **Bottom**, **Lower Third**, or **Top** zones, **Left / Center / Right** alignment, and a `0–40%` height slider that stays clear of player controls while respecting embedded anime sign positioning by default. All caption preferences sync and back up automatically.

**8 Languages + Arabic RTL**
- Added native in-app localization for **English**, **Hindi**, **Spanish**, **Portuguese (Brazil)**, **Arabic (RTL)**, **French**, **Indonesian**, and **Turkish**, with instant switching in **Settings → Appearance** and on the Welcome screen.

**Editorial Home Redesign, 5-Step Onboarding & Unified Navbar**
- Rebuilt onboarding into 5 focused steps (**Welcome**, **Profile**, **Content Regions**, **Look & Feel** with live Dark/AMOLED & Liquid/Frosted preview, and **Playback & Ready**).
- Refreshed the Home screen with a vertical right-edge hero slide indicator, cleaner shadowed hero metadata, a centered **All** category wheel, dedicated per-tab Hero carousels, a 100-episode filter keeping long-running daily soaps out of the Hero banner, full Top-10-to-bottom deduplication, redesigned Continue Watching cards with clear logos, and calibrated Large poster scaling.
- Unified Liquid and Frosted navbars into a sleeker `56dp` icon-only pill with a detached circular Profile avatar orb, and fixed occasional stuck icon glow states and Top 10 scroll position jumps.

**Offline Seeking, Search Speed & Stability**
- Fixed forward and backward seeking on downloaded cloud videos (`MKV` without cues, unindexed/fragmented `MP4`, `MPEG-TS`, and event `HLS` streams) using background indexers with zero UI stutter.
- Upgraded Search and Media Details with faster locale-aware metadata routing, deeper regional series catalogs, and tighter undo confirmation dialogs across the app.
---

### What's New in Euthopiar v1.8.1

**Playback & Player Polish**
- Fixed an audio issue where quiet or non-dialogue scenes could fade out to near-silence on earphones when audio enhancements were turned off, and balanced surround-to-stereo downmixing.
- Refined Hold-for-2x playback so slight thumb movement no longer cancels 2x speed or accidentally opens brightness/volume sliders, with a sleeker, dead-center `2x` indicator pill.
- Smoothed out the Episode Selector panel opening animation and drag responsiveness.

**Faster Loading & Smarter Search**
- Upgraded Search with instant on-device catalog matches while typing, Enter-to-search for full catalog lookup, and smarter ranking that brings the closest match and newest releases to the top.
- Added persistent on-device caching for show/movie details, logos, ratings, TV seasons, and searches while eliminating duplicate metadata fetches in the Player, Details, and Home screens for faster reopening and lighter network usage.
---

### What's New in v1.8.0

- **Viscoelastic Liquid Glass Physics & Luminous Porcelain Play CTA:** Added directional press-and-drag squash-and-stretch with 3D lens tilt, coupled elastic recoil springs, and caustic edge highlights across buttons, cards, and every player control. Upgraded the primary Play CTA to opaque Luminous Porcelain with poster-tinted ambient glow and fixed hero expansion clipping.
- **Frameless Cinema Episode & Season Carousel:** Replaced the boxed episode panel with a full-width bottom-anchored Cinema Carousel featuring a live blurred backdrop veil, horizontal Season pill strip, 16:9 episode filmstrip in landscape (wide editorial cards in portrait), animated `"PLAYING"` equalizer indicator, smooth swipe-to-dismiss physics, and clean HUD yielding with zero overlap.
- **Video Decoder Selection (Auto / HW / SW) & Player Upgrades:** Added live runtime Hardware / Software / Auto video decoder switching via a 1-tap `HW`/`SW` player HUD pill and Player Settings (with active codec readout and automatic HW -> SW fallback on playback errors), improved offline downloaded container detection, wired Previous Episode controls, persisted aspect ratio, and preserved playback speed across consecutive episodes.
- **Premium Animated Pixel Avatars & Gift Box Improvements:** Introduced 4 exclusive looping pixel-art profile avatars (*Sakura Cyber Cat*, *Cinema Bot*, *Skyline Owl*, and *Minty Shiba*) with crisp nearest-neighbor sprite animation, unlockable via Creator codes or Studio profile grants. Eliminated Gift Box main-thread sprite lag, redesigned the Supporter Wall and unlock dialogs, and fixed duplicate gift key crashes.
- **Long-Press Refinement, Catalog Regions & Stability:** Streamlined long-press menus to `Glass Menu` and `Trailer Card` with upright saved-checkmark animations and uniform hairline dividers, introduced `Cinema Outline` Top 10 numerals, added a dedicated **Catalog Regions** settings page with TMDB quota optimizations, and verified full Android 10+ (`API 29+`) compatibility.
---

### Hotfix Highlights

- **Startup Stability & Android 13 Shader Fixes:** Fixed SkSL `float`/`half` type mismatches on Android 13 (`API 33`) GPUs, added safe fallbacks around `RuntimeShader`, `RenderEffect`, offscreen backdrop recording, and window blur attributes, and added R8 keep rules for Creator Gift models (`com.catflix.core.gifts.**`).
- **Smooth, Lighter Start Ignition:** Replaced the heavy full-screen fluted-glass pixel shader on Ignition's shimmering vertical lines with lightweight native-DPI hardware gradient lines that continue shimmering across the pitch-black backdrop alongside the overhead volumetric beam, while sharing wordmark geometry and deferring startup popups until ignition completes (leaving Liquid Glass untouched across the navbar, header, and Home).
- **Google Sign-In Compatibility (Samsung One UI & Android 13+):** Moved Credential Manager calls onto `Dispatchers.Main`, switched primary sign-in to `GetSignInWithGoogleOption` (bypassing One-Tap cooldowns and disabled One-Tap toggles), added `GetGoogleIdOption` + Legacy Play Services `GoogleSignIn` intent fallbacks, added R8 keep rules for Credentials & Play Services Identity, and fixed `findActivity()` context unwrapping across Onboarding, Settings, and GiftBox.
- **APK Size Fix (~11.45 MB Saved):** Re-encoded all 22 bundled `512x512` profile & supporter avatars from uncompressed PNGs (`12.20 MB`) to lossless-crisp RGBA WebP (`0.75 MB`), restoring release APK size back down to `~30 MB` alongside full R8 code & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).
---

### Hotfix Highlights

- **Startup Stability & Android 13 Shader Fixes:** Fixed SkSL `float`/`half` type mismatches on Android 13 (`API 33`) GPUs, added safe fallbacks around `RuntimeShader`, `RenderEffect`, offscreen backdrop recording, and window blur attributes, and added R8 keep rules for Creator Gift models (`com.catflix.core.gifts.**`).
- **Smooth, Lighter Start Ignition:** Halved initial wordmark path slicing, downsampled the non-glass fluted reveal shader to `0.5x`, and paused background Liquid Glass/Haze blurs, tilt sensors, Coil preloads, update checks, and notification permission prompts while the pitch-black ignition curtain is active — keeping the exact same visual sequence with dramatically lower startup frame compute.
- **Google Sign-In Compatibility (Samsung One UI & Android 13+):** Moved Credential Manager calls onto `Dispatchers.Main`, switched primary sign-in to `GetSignInWithGoogleOption` (bypassing One-Tap cooldowns and disabled One-Tap toggles), added `GetGoogleIdOption` + Legacy Play Services `GoogleSignIn` intent fallbacks, added R8 keep rules for Credentials & Play Services Identity, and fixed `findActivity()` context unwrapping across Onboarding, Settings, and GiftBox.
- **APK Size Fix (~11.45 MB Saved):** Re-encoded all 22 bundled `512x512` profile & supporter avatars from uncompressed PNGs (`12.20 MB`) to lossless-crisp RGBA WebP (`0.75 MB`), restoring release APK size back down to `~30 MB` alongside full R8 code & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`).
---

![Euthopiar Mobile v1.7.0](https://raw.githubusercontent.com/TheARCreactorGUY/Euthopiar/main/screenshots/release_v1.7.0.jpg)

## Euthopiar v1.7.0

### Creator Gift Box, VIP Vault & BMAC Tiers
- **Creator Gift Box & Secret Drops:** Unwrap exclusive creator gifts and redeem community drop codes synced cleanly to your Google account with signed receipt verification and clock-tamper protection.
- **Buy Me a Coffee Supporter Tiers:** Added **Starter Drop** (`$1 or less`), **Curator Pick** (`$1.01–$5`), and **Full Vault Pass** (`$5+ / BMAC Member`) rewards, including an interactive Curator Pick selector and automatic all-access vault unlocking for Members & `$5+` supporters.
- **One-Account Shift Perks:** Shift your active BMAC membership or donation perks between Google accounts anytime while keeping rewards active on one account at a time.
- **Obsidian Liquid Glass Preview Stage:** Redesigned creator wardrobe lets you audition all **14 Collector Avatars** and **9 animated Pixel Art Scenes** (`Neon Skyline`, `Midnight Cinema`, `Starlight Arcade`, `Sunset Overdrive`, `Rooftop Cinema`, `Zen Courtyard`, `Midnight Tram`, `Ocean Observatory`, `Alpine Station`) live before unlocking.
- **BMAC Supporters Wall:** Added a dedicated **BMAC Members & Donators Wall** celebrating community supporters with privacy-safe display names and tier badges.

### UI Polish, Performance & Bug Fixes
- **Zero-Lag Blur Dismissal:** Fixed the legacy post-dismiss background blur delay when closing dropdowns, popups, and dialogs across the app.
- **Warm-Start Black Screen Fix:** Eliminated black-screen flashes when resuming Euthopiar from recents or background.
- **Refreshed Profiles & Liquid Glass Refinement:** Added 8 redesigned default avatars, improved Profile Studio layout spacing, smooth item-removal physics, and TV Companion polish.
---

## Euthopiar v1.6.0 Stable

### Ecosystem & TV Connect v2
- **Persistent TV Connection:** Added foreground/background lifecycle awareness, Wi-Fi `NetworkCallback` detection, WebSocket generation fencing, and exponential auto-reconnect backoff (`RECONNECTING` state) with seamless DHCP IP-drift healing so TV pairing survives app switching and network drops.
- **Triple-Layer LAN Discovery & QR Deep Link:** Upgraded TV discovery with `WifiManager.MulticastLock`, API 34+ `registerServiceInfoCallback`, serialized IPv4-first NSD resolution, UDP broadcast probing (`47832`), `/api/v1/info` verification, and `euthopiar-tv://pair` QR code pairing.
- **Redesigned Remote & Series Episode Casting:** Added sculpted circular D-Pad with hold-repeat, gesture touchpad toggle, segmented volume rocker, 6-digit OTP PIN input, global dismissible Quick Remote Pill, live TV status in Settings, and direct per-episode `"Play on TV"` casting on Series/Anime details.

### Playback, Downloads & Search
- **Player Visuals & Quality Detection (#23):** Enforced true `#000000` AMOLED black shutter/bars and short-edges cutout rendering, stopped spurious quality toast popups on HUD hide, and prioritized decoded ExoPlayer frame dimensions ahead of brand/bitrate-stripped metadata badges.
- **Default Stream Quality Honored (#31):** Fixed the missing `480p`/`1440p` fallback auto-play quality mapping, hardened resolution regexes against substring collisions (`2kbps` / `480p HDTV`), and wired user quality preferences into Download Sources Hero ranking and Batch Episode Downloads.
- **Reliable Scrapers, Matching & P2P (#24):** Restored official plugins repo sync (`TheARCreactorGUY/Plugins`), moved scraper timeouts inside semaphore permits to prevent queue starvation, hardened `MatchScorer` against prefix false-positives, added tiered readiness wait & P2P timeouts/tracker fallbacks, and prioritized healthy Direct CDN streams over `< 100`-seed torrents.
- **Fast Progressive Global Search:** Global search now surfaces TMDB results immediately while plugins and Stremio addons complete concurrently under bounded timeouts (`3.5s–4.5s`), and deduplicates cross-source duplicates cleanly while keeping Live TV and plugin catalogs enabled by default.

### Catalogs, Onboarding & Discovery
- **First-Class Home Anime Tab (#25):** Added dedicated Trending, Top Rated, Anime Films, Action & Shonen rows plus `"Top 10 Anime today"` directly on Home.
- **Onboarding Startup Stability Fix (#26):** Eliminated the `VerifyError` crash on affected Android ART devices caused by dual `Color` default parameters in `onboardingGlassSurface`.
- **Clearer Plugin & Addon Setup Copy (#22):** Updated Repositories, Addons, and P2P cards in Plugins settings with clearer setup guidance.

### Credits
- Thanks to `@Kratosgado` for contributing PR #26 (onboarding `VerifyError` fix) and PR #31 (`Default stream quality` preference alignment) as well as highlighting global search latency improvements!
---

# Euthopiar Mobile v1.4.0

> Major visual, motion, and playback engine release introducing live AGSL **Liquid Glass**, calibrated **Apple Frosted Haze**, bespoke **12-pair navbar tab transitions**, and upgraded **plugin runtime metadata**.

---

## ✨ What's New

- **Liquid Glass & Apple Frosted Haze Engine:** Added live AGSL optical refraction, curved specular catchlights, per-corner shape radius extraction, tactile press swell/bloom, and calibrated 2-layer Apple Spotlight-style Frosted Haze across the floating navbar, navigation rail, sticky headers, bottom sheets, dialogs, and popovers.
- **12-Pair Navbar Tab Transition Choreography:** Designed distinct directional, depth, and vertical-arc spring transitions for all 12 ordered tab hops across **Home**, **Search**, **Library**, and **Profile**, honoring **Liquid** vs **Frosted** physics, RTL layout mirroring, and **Reduce Motion**.
- **Seamless Screen & Overlay Continuity:** Extended header backdrops seamlessly behind pinned tabs in **Media Details**, kept flat page headers flat in **Search**, **Library**, and **Plugins**, added live video `TextureView` backdrop capture for **Player** glass controls and side panels, and routed in-window dropdown popovers through shared `GlassOverlayHost` layers with Hardware Back dismissal.
- **Plugin Runtime & Stream Metadata Upgrade (`:core`):** Enhanced structured JS plugin runtime metadata extraction, stream parsing, and adaptive player stream quality selection.

## 🛠️ Fixes & Stability

- **Haze & RenderNode Cycle Hardening:** Eliminated self-nesting `.hazeSource` containers across Settings, Search, Library, and Onboarding screens, prevented cross-window blur leaks inside dialogs/sheets, and isolated `PlaylistDetailView`'s backdrop controller with a structural ancestor-source cycle guard.
- **Hero Carousel & Press Interaction Polish:** Decoupled hero action controls cleanly with tactile liquid press glow and per-chip frosted/liquid metadata pills.

---

## 📦 Build Info

- **Version:** `1.4.0` (`versionCode 15`)
- **Optimization:** R8 full code minification + resource shrinking enabled
- **Upgrade Path:** Direct in-place OTA/APK upgrade over `v1.3.1-Stable` and earlier versions (same signing key, zero data loss)
---

# Euthopiar Mobile v1.3.1-Stable

> ⚡ **Urgent Performance & Cache Hotfix:** Fixes the severe poster, content row, and metadata loading slowdown introduced in `v1.3.0-Stable` and makes cold launches and page transitions dramatically faster.

---

## 🛠️ What's Fixed

- **Fixed Live Disk Cache Corruption (`image_cache` & `http_cache`):** Automatic cache maintenance and manual cache clearing previously deleted individual files/folders directly inside Coil's `image_cache/` and OkHttp's `http_cache/` while their `DiskLruCache` journals were open in memory — causing cache misses and full network re-downloads on every page. Both stores are now exclusively managed through Coil 3 and OkHttp's official LRU & clear APIs, and Android/Room system artifacts (`euthopiar_database.lck`, `oat_primary/`) are strictly protected.
- **Eliminated Cold-Start Disk & Sync Contention:** Deferred background cache maintenance (20s post-launch, 12-hour interval with O(1) fast-path skip) and cloud/tracker reconciliation until after Home catalog & posters finish hydrating, so startup I/O and network bandwidth go 100% to loading content.
- **Preserved In-Memory Poster Cache Across Pages:** Removed aggressive `TRIM_MEMORY_RUNNING_LOW` bitmap cache wiping in `EuthopiarApp.onTrimMemory()`, keeping hot posters and backdrops cached in RAM when switching between Home, Details, Search, and Library.
- **Single-Flight Zero-Reflection DNS-over-HTTPS (`DohDns`) & HTTP Cache Freshness Fix:** Added single-flight lookup coalescing (eliminating cold-start DNS thundering herds when dozens of posters & API calls resolve simultaneously), replaced Jackson reflection parsing with zero-reflection `kotlinx.serialization.json` (100% R8-safe), parallelized host prefetching at boot, and stripped upstream CloudFront `Age` / `Expires` headers in `ForceCacheInterceptor` so newly cached TMDB responses are genuinely fresh for 30 minutes instead of being treated as expired on arrival.
- **Faster Home First-Paint:** Initial Home load now fetches core feeds + first 6 curated discovery rails in parallel with Stremio catalogs (bounded by a 5s startup ceiling so a slow third-party addon cannot stall launch), loading remaining rails smoothly as you scroll.

---

## 📦 Build Info

- **Version:** `1.3.1-Stable` (`versionCode 14`)
- **Optimization:** R8 full code minification + resource shrinking enabled
- **Upgrade Path:** Direct in-place OTA/APK upgrade over `v1.3.0-Stable` and earlier versions (same signing key, zero data loss)
---

# Euthopiar Mobile v1.3.0-Stable

> 📺 **Euthopiar Android TV is now LIVE!** Pair your phone with the new 10-foot Android TV edition at **[TheARCreactorGUY/EuthopiarTV](https://github.com/TheARCreactorGUY/EuthopiarTV)** for instant playback handoff, live remote control, phone keyboard typing, and 1-tap addon/Debrid sync.

---

## ✨ New Features

- **📺 Euthopiar TV Companion & Smart Hybrid Playback Handoff:**
  - Auto-discover **Euthopiar Android TV** ([TheARCreactorGUY/EuthopiarTV](https://github.com/TheARCreactorGUY/EuthopiarTV)) over Wi-Fi via `_euthopiar._tcp.` mDNS or pair manually via IP + 6-digit PIN.
  - **"Play on TV"** directly from the Video Player Cast sheet or the Media Details action bar — hands off the active stream URL, HTTP headers, subtitle track, playback timestamp, and canonical media metadata while automatically stripping phone-local loopback streams so the TV resolves natively.
  - **Live TV Remote & Phone Keyboard:** Control playback (`-10s`, `Play/Pause`, `+10s`, `Prev/Next Episode`, `Stop`, `Volume`), navigate with a tactile D-pad, type into TV search/input fields from your phone keyboard, and push your Repositories, Stremio Addons, and Debrid API keys to your TV in one tap.
- **📡 Direct DLNA / UPnP Smart TV Casting & Android 11+ External Players:**
  - Cast direct HTTP/HLS/DASH streams to any standard DLNA / UPnP `AVTransport` Smart TV or media renderer on your local network.
  - Added Android 11+ package visibility queries so installed external players (**VLC**, **MX Player**, **Just Player**, **MPV**, **Nova Video Player**) are detected reliably.
- **☁️ Google Cloud Sync Tombstone & Server-Watermark Overhaul:**
  - Soft-delete tombstones (`is_deleted = true`, `client_updated_at_ms`) across **Watchlist**, **Continue Watching / Playback History**, **Playlists**, **Profiles**, and **Addons** so deletions propagate cleanly across all devices without resurrecting on pull.
  - Server-authoritative pull watermarks (`max(updated_at)`) eliminate device clock-skew sync misses, paired with atomic `sync_user_playlists_v2` RPC execution.
- **🔄 Trakt.tv Out of Maintenance & 3-Way Tracker Sync Hardening:**
  - Restored full **Trakt.tv** PKCE OAuth 2.0 authentication with automatic `401` refresh-token rotation and two-way Watchlist + Episode/Movie History sync.
  - Redesigned **Trakt.tv** & **Simkl** integration cards and connection sheets with monochrome glass surfaces, live status pills, and tactile spring physics.
  - Hardened 3-way sync overlap between **Google Cloud**, **Trakt.tv**, and **Simkl** with mutex serialization, tombstone preservation, monotonic watch-progress merging, and loop prevention.
- **🧹 Thoughtful Smart Auto-Cache System:**
  - New `AppCacheManager` with user-first eviction priority (**1.** Stale OTA update APKs & orphaned stream buffers → **2.** Idle P2P torrent cache → **3.** Video playback buffers → **4.** HTTP metadata cache → **5.** Oldest untouched thumbnails), keeping recent Home/Details artwork fast (14-day minimum image window) and **strictly protecting offline downloads**.
  - Configurable **Automatic cache cleanup**, **Max cache limit** (`250 MB` / `500 MB` / `1 GB` / `2 GB`), **Stale cache retention** (`3` / `7` / `14` / `30 Days`), **Auto-clear P2P cache on player exit**, low-storage emergency guard (<512 MB free), and a 4-category **Cache Breakdown** with individual **Clear** actions.
- **🛡️ Option to Disable P2P Torrent Streams:**
  - Added **"Allow P2P torrent streams"** toggle directly in **Settings → Plugins & addons** (on both the **Repositories** and **Addons** tabs) and **Settings → Playback**.
  - Turning P2P OFF immediately shuts down the native BitTorrent engine, filters out P2P/magnet streams across the player and downloader (hiding the `P2P` download tab when Debrid is off), and prevents Debrid-to-P2P swarm fallback while still allowing HTTPS Debrid streams when configured.

---

## 🐛 Bug Fixes & Stability

- **Fixed Cast Refresh Crash (v1.2.0):** Declared `CHANGE_WIFI_MULTICAST_STATE` in `AndroidManifest.xml`, wrapped `WifiManager.MulticastLock` acquire/release in safe `try/catch` blocks, and added a concurrency guard (`scanGuard`) so tapping Refresh in the Cast sheet never crashes.
- **Fixed HTTP Metadata Disk Cache Clear:** `Storage & cache` now properly evicts `DohDns.metadataClient` disk cache instead of the uncached base client, and clearing P2P cache when idle no longer spins up the native torrent engine.
- **Protected Active Sequential Stream Sessions:** `SequentialStreamManager.cleanOrphanedCache` now preserves any currently active playback session directory.
- **R8 Release Hardening:** Added explicit keep rules for all `@Serializable` sync, TV companion, and Room models in the R8-minified release build.
---

# Euthopiar v1.2.0-Stable — Tablet & Landscape Overhaul, Persistent Batch Downloads & Sync Efficiency

This release brings full horizontal, tablet, and foldable UI compatibility across every screen, persistent multi-episode batch downloading with redesigned frosted glass controls, tighter Supabase bandwidth optimization, and add-on/stream stability fixes.

---

## ✨ What's New

### 📱 Horizontal, Tablet & Landscape Layout Support
* **Adaptive Window & Cutout Geometry**: Added `WindowDimensions` (`WindowWidthClass` / `WindowHeightClass`) and shared navigation clearance (`NavigationLayoutState`) across Home, Search, Library, Profile, Settings, Player, Onboarding, Walkthrough, and modal sheets.
* **Persistent Side Navigation Rail**: Introduced `FrostedNavigationRail` on wide and landscape screens with dedicated start clearance, ensuring navigation stays visible in Library, Search, and across keyboard/scroll interactions.
* **Responsive Media Details Split View**: Organized wide and landscape screens into a balanced two-column layout with scrollable `AppTabRow`, non-overlapping quick action tiles, adaptive season/batch controls, and responsive episode rows.

### ⬇️ Persistent Batch Episode Downloads
* **Application-Scoped Coordinator**: Moved multi-episode resolution and queueing into `BatchDownloadCoordinator`, preserving live progress and download states when leaving Media Details and returning later.
* **Redesigned Frosted Download Sheet**: Rebuilt `MultiEpisodeDownloadSheet` with attached frosted glass styling, smoother dropdown transitions, season switcher, episode selection filter, preferred quality selector, and background preflight checks.

### ⚡ Supabase Sync Efficiency & Performance
* **Traffic & Egress Reduction**: Added `SyncEfficiencyPolicy` with a 5-minute auto-pull cooldown and per-domain content hash caching (`profiles`, `settings`, `addons`, `playlists`) to prevent redundant network requests and Free-Tier egress spikes (paired with schema update `004_sync_efficiency_and_addons_rpc.sql`).
* **UI Blur Performance Toggle**: Added a clear **UI Blur** toggle in Appearance Settings so users on lower-end devices can control backdrop blur overhead cleanly.

---

## 🐛 Bug Fixes & Stability
* **Media Details Landscape Episode Stack**: Fixed `AnimatedContent` layout stacking in the wide split Episodes view where the season selector, episode range buttons, episode rows, and pagination controls could overlap.
* **CNCVerse & Stremio Add-on Parsing**: Hardened add-on metadata parsing (`AddonMetaParser`, `HomeCatalogParser`, `MatchScorer`) and improved stream resolution reliability in `StreamsRepository`.
* **Download & Playback Networking**: Improved retry, pause/resume state tracking, and sequential/download error handling across `DownloadEngine`, `DownloadRepository`, and `PlayerPlaybackNetworking`.

---

## 📦 APK Installation & Verification

| Property | Value |
| :--- | :--- |
| **Package (`applicationId`)** | `com.catflix` |
| **File Name** | `Euthopiar-v1.2.0-Stable.apk` |
| **File Size** | `30.57 MB` |
| **SHA-256 Checksum** | `8CA7A85300DC6C05EE791A1BCE00490203B82C706A52A5BFE8BC06867227014F` |

---

## 📥 How to Install
1. Download **`Euthopiar-v1.2.0-Stable.apk`** below.
2. Tap the downloaded file and select **Install** (allow *Install unknown apps* if prompted).
3. Existing users on `v1.1.0-Stable` can install directly over the previous version—all local settings, watch history, playlists, and plugins are preserved.
---

# Changelog

