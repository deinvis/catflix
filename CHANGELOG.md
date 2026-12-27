## Catflix v1.1.46

- **TV ao vivo (nova aba):** Adicionada a aba **Ao vivo** no menu entre Busca e Biblioteca, com lista de canais, categorias, busca por canal ou programa, e "agora / em seguida" na própria lista. O catálogo e a grade de programação são baixados em segundo plano e guardados localmente, então a lista abre mesmo sem internet.
- **Mini player e tela cheia:** Tocar num canal abre um mini player sobre a lista; tocar de novo expande o vídeo em tela cheia, em paisagem, com seletor de canais, troca de fonte, volume e play/pause. Sem comercial, sem seek: é transmissão ao vivo.
- **Buffer de arranque de 10 s:** O canal só começa a tocar depois de ~10 s já carregados, e a folga continua na frente do que está tocando. Travadas curtas do stream deixam de aparecer na tela.
- **Failover entre fontes:** Quando um endereço do canal falha, o player tenta o próximo automaticamente antes de mostrar erro.
- **Canais sem grade:** Canais cujo guia não publica programação aparecem normalmente, marcados como "Sem guia", em vez de pegar emprestada a grade de outra afiliada.
- **Identidade de canais:** Qualidade (HD/SD/4K) não separa canais; regiões explicitamente diferentes (`GLOBO RJ` × `GLOBO SP`) continuam separadas; a grafia sem região é agrupada quando só existe uma variante regional.
- **Traduções:** `nav_live` em português, inglês, espanhol e francês.
- **Version Bump:** versionCode `78` → `79`, versionName `"1.0.46"` → `"1.1.46"`.

---

## Catflix v1.0.46

- **Séries — Botão Marcar como Assistido:** Refatorado o comportamento do botão de status em séries na tela de detalhes para suportar 3 estados intuitivos (Não assistido, Assistindo e Assistido). Ao marcar, apenas episódios lançados (excluindo especiais/temporada 0) são marcados; desmarcar um único episódio altera para "Assistindo", e re-clicar desmarca todos com suporte a Undo via Snackbar.
- **Version Bump:** versionCode `77` → `78`, versionName `"1.0.45"` → `"1.0.46"`.

---

## Catflix v1.0.45

- **Avatares:** Adicionado o novo avatar `sarah_1` (`sarah_1.jpg`) e removidos os avatares anteriores (Rutz, Nath, Bagi, Lipe) da lista de seleção de perfis.
- **Version Bump:** versionCode `76` → `77`, versionName `"1.0.44"` → `"1.0.45"`.

---

## Catflix v1.0.44

- **Classificação Avançada de Idiomas de Fontes:** Melhorada a detecção e o mapeamento de áudios e legendas (dubladas, legendadas, PT-BR, originais).
- **Classificação Personalizada pelo Usuário:** Permitido que o usuário defina regras e sobrescritas manuais de classificação para fontes e addons específicos.
- **Ordem de Prioridade Customizada por Categoria:** Adicionada seleção de ordem de prioridade separada tanto entre as fontes legendadas quanto entre as dubladas nas configurações de reprodução.
- **Sincronização em Nuvem:** Classificações de fontes e ordens de prioridade são salvas automaticamente na nuvem via Supabase para sincronização entre dispositivos.
- **Version Bump:** versionCode `75` → `76`, versionName `"1.0.43"` → `"1.0.44"`.

---

## Catflix v1.0.43

- **Filtros de fontes no player:** Separados os conceitos de tipo (P2P vs Direct), resolução (4K, 1080p, 720p, 480p) e idioma/áudio em barras de filtros independentes.
- **Detecção de fontes e áudio:** Melhorada a detecção de resoluções, áudio PT-BR/dublado e fontes FrostStream.
- **Preferência de Conteúdo Dublado no Topo:** Adicionada config de preferência de áudio/conteúdo nas configurações de reprodução; quando configurado para dublado, fontes do FrostStream e outras dubladas em PT-BR aparecem no topo das opções.
- **Version Bump:** versionCode `74` → `75`, versionName `"1.0.42"` → `"1.0.43"`.

---

## Catflix v1.0.42

- **Favoritos (Biblioteca → Listas):** A lista passa a ser montada pela união dos favoritos salvos com a watchlist, o histórico e os metadados do TMDB, mantendo **todos** os títulos favoritados na ordem original. Títulos ainda sem metadados aparecem como linha skeleton (sem toque) e são preenchidos quando o TMDB responde — a consulta acontece apenas ao abrir a lista, nunca em segundo plano.
- **Favoritos — Tempo restante:** O total de tempo restante recalcula automaticamente conforme as durações reais chegam, em vez de ficar travado em 0min.
- **Listas — Badge "Salvos":** O contador passa a exibir a soma de filmes + séries salvos, e não apenas o subfiltro ativo.
- **Assistindo — Séries:** "Assistindo" agora é um estado selecionável em séries na folha de Minha lista, e o botão reflete esse estado. Filmes permanecem sem escolha manual: o estado existe só por reprodução real.
- **Assistindo — Inserção automática:** Assistir ou marcar um episódio de uma série que nunca esteve em Minha lista insere a série automaticamente com status "Assistindo".
- **Sincronização com trackers:** Trakt recebe "Para ver" e "Assistindo" na watchlist; Simkl separa `watching` e `plantowatch`, move entre as listas ao trocar de estado e agora também reconcilia a lista `watching` no pull, além de remover do Simkl quando o título sai de Minha lista; Stremio recebe apenas a linha na biblioteca, sem estado.
- **Version Bump:** versionCode `73` → `74`, versionName `"1.0.41"` → `"1.0.42"`.

---

## Catflix v1.0.41

- **Configurações — Botão Sincronizar (Stremio):** Ajustado o alinhamento, espaçamento horizontal e estado de sincronização do botão na integração do Stremio, eliminando o desalinhamento visual do texto.
- **Version Bump:** versionCode `72` → `73`, versionName `"1.0.40"` → `"1.0.41"`.

---

## Catflix v1.0.39

- **Avatares — Remoção do nath_2:** Removido o arquivo e a referência do avatar `nath_2` nas opções de perfil.
- **Version Bump:** versionCode `70` → `71`, versionName `"1.0.38"` → `"1.0.39"`.

---

## Catflix v1.0.38

- **Novos Avatares:** Adicionados novos avatares personalizados (`rutz_1`, `rutz_2`, `nath_1`, `nath_2`, `bagi_2`, `bagi_3`, `lipe_1`, `lipe_2`) à lista de avatares disponíveis para seleção nos perfis de usuário.
- **Version Bump:** versionCode `69` → `70`, versionName `"1.0.37"` → `"1.0.38"`.

---

## Catflix v1.0.37

- **Barra inferior — Avatar do perfil:** Aumentado o tamanho do ícone do avatar na barra de navegação inferior para maior destaque e proporção visual.
- **Política de Privacidade:** Adicionada e traduzida a página de política de privacidade (`privacy/index.html`) para o Catflix em português.
- **Version Bump:** versionCode `68` → `69`, versionName `"1.0.36"` → `"1.0.37"`.

---

## Catflix v1.0.35

- **Favoritos e Assistidos:** Ao desmarcar um título como assistido, o status de favorito também é desmarcado automaticamente caso estivesse favoritado.
- **Minha Lista & Progresso:** Marcar um conteúdo como assistido ou reproduzi-lo não insere mais automaticamente conteúdos fora da watchlist na "Minha Lista". O estado da lista só se altera para conteúdos que já estão na watchlist ou em playlists.
- **Version Bump:** versionCode `66` → `67`, versionName `"1.0.34"` → `"1.0.35"`.

---

## Catflix v1.0.33

- **Trakt Sync — Favoritos oficiais:** Implementada a sincronização bidirecional completa com os favoritos oficiais do Trakt (`GET/POST /users/me/favorites` e `/sync/favorites`), permitindo importar e exportar favoritos de filmes e séries nativamente.
- **Trakt Sync — Histórico de Episódios:** Corrigido o histórico de sincronização do Trakt que filtrava apenas filmes (`type = "movies"`), permitindo agora a sincronização completa de episódios assistidos de séries.
- **Library & Sync — Notificação de Conclusão:** A marcação de episódios assistidos agora dispara automaticamente a sincronização do histórico com o Trakt e Simkl em tempo real.
- **Version Bump:** versionCode `64` → `65`, versionName `"1.0.32"` → `"1.0.33"`.

---

## Catflix v1.0.32

- **Addons — Integração Harbor Community & Addons.net:** Adicionados repositórios de addons do Harbor Community e do Addons.net ao Catflix. Agora os usuários podem instalar addons de conteúdo direto do app, incluindo addons do Harbor Community, Addons.net e outras lojas de addons Stremio. Os addons são sincronizados com a conta do usuário quando logado.
- **Addons — Novos addons padrão:** Incluídos URLs de manifest do Harbor Community (`https://harborcommunity.org/manifest.json` e `https://harbor-api.vercel.app/manifest.json`) e Addons.net (`https://addons.net/manifest.json`) na lista padrão de addons.
- **Version Bump:** versionCode `63` → `64`, versionName `"1.0.31"` → `"1.0.32"`.

---

## Catflix v1.0.30

- **Supabase & Trakt Sync:** Corrigido o sync de favoritos no Supabase (mesclagem de `favorite_media_ids`) e adicionado suporte a sincronização dos **Favoritos oficiais do Trakt** (`/users/me/favorites`), além de listas personalizadas ("Favorites" e "Favoritos").
- **Persistência ao desmarcar episódios/séries:** Ao desmarcar episódios, temporadas ou a série inteira como não assistidos, o aplicativo agora remove do histórico do Trakt/Supabase e impede que o sync sob demanda re-marque os episódios ao reabrir a tela.
- **Sinopse dos episódios sem duplicação:** Exibição da sinopse adicionada nos cards de rolagem lateral e corrigida na visão em lista (ao expandir o card, a sinopse não é mais duplicada).
- **Home — Ordem da Watchlist:** A lista de filmes ("Sua lista de filmes") agora é exibida acima da lista de séries ("Sua lista de séries") na tela inicial.
- **Home — Long-press em "Continuar assistindo":** Exibe menu focado em 3 ações: **Marcar como assistido**, **Ver detalhes** e **Remover**.
- **Long-press — Compartilhar:** Removido o botão de Compartilhar do menu de long-press nos cards normais.
- **Detalhes de Séries — Long-press em episódios:** Menu de ações ao pressionar episódios com opções para marcar/desmarcar episódio, temporada inteira ou série completa.
- **Version Bump:** versionCode `61` → `62`, versionName `"1.0.29"` → `"1.0.30"`.

---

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