## Catflix v1.0.29

- **Build Fix:** Fixed Kotlin DSL plugin syntax in `build.gradle.kts` and missing imports/references in `MediaDetailsLayoutPresets.kt` (`tvFocusable`, `LiquidGlassVariant`, `glassElevationShadow`) and `HomeViewModel.kt` (`history.provider`).
- **Version Bump:** versionCode incremented from 60 to 61, versionName from "1.0.28" to "1.0.29" per project conventions.

---

## Catflix v1.0.28

- **Detalhes — download dos presets:** botão ao lado de "Assistir" virou **círculo pérola claro** com glifos escuros em todos os estados (igual ao da tela de detalhes principal).
- **Detalhes — ações:** ícones de **lista, assistido e favoritar** agora ficam **coloridos/ativos** somente quando a ação está ligada; cores consistentes (lista: azul claro, assistido: verde claro, favoritar: vermelho).
- **Detalhes — Compartilhar:** botão **removido** da barra superior (tabela e celular), junto com a função `handleShare` e as strings `details_share*` dos 4 idiomas.
- **Home — Long-press em "Continuar assistindo":** ao pressionar por cima do card, abre o sheet padrão de long-press com **Ver detalhes**, **Marcar como assistido** (conclui apenas o episódio em séries) e **Remover de Continue assistindo**.
- **Home — Avatar da barra inferior:** já estava aumentado de 46dp/50dp para 52dp/54dp; nesta versão as proporções ficaram compacta/normal ajustadas.
- **Episódios horizontais:** sinopse passa a ser exibida em até **5 linhas** no rodapé do card; textos maiores são cortados com reticências.

--- 

## Catflix v1.0.27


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