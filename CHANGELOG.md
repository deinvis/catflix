## [0.3.46] - 2027-01-02

### Correções (continuar assistindo e sincronização)
- **Continuar assistindo duplicado:** deduplicação de itens por título/mídia/episódio ao montar a lista, evitando cartões repetidos entre dispositivos (inclusive quando o mesmo progresso existe com provider/ID legado diferente ou minutagens divergentes).
- **Proteção contra perda de progresso no sync:** a limpeza de registros legados de playback no pull completo agora só remove linhas antigas quando já existe equivalente canônico, evitando sumiço/ressurreição indevida de estado assistido entre aparelhos.
# Changelog

## [0.3.44] - 2027-01-02

### Melhorias no modo TV / controle remoto
- **Foco DPAD mais confi�vel:** 	vFocusable agora reconhece sele��o por Enter/DPAD Center/Numpad Enter/Espa�o no KeyDown (com consumo no KeyUp), evitando falhas de clique com controles de TV.
- **Navega��o por controle:** bot�es/itens com foco TV mant�m comportamento consistente em Android TV/Google TV (foco visual + acionamento por controle).
- **Base existente preservada:** manifest j� declara suporte Leanback/touchscreen opcional; melhorias aplicadas sem alterar fluxo mobile.
## [0.3.45] - 2027-01-02

### Novas Funcionalidades (TV Advanced, TmdbEnrichment & Offline Sync Queue)
- **M�dulo Android TV Avan�ado:** Suporte a Leanback, focus navigation e estruturas para servidor de gerenciamento local.
- **Enriquecimento TMDB (`TmdbEnrichmentService`):** Enriquecimento autom�tico de metadados para itens de IPTV e cat�logos.
- **Fila de Sincroniza��o Offline (`TrackingPendingActionEntity`):** Persist�ncia Room para a��es de tracking pendentes (favoritos, progresso, scrobble) com suporte offline-first e resili�ncia LWW.

## [0.3.44] - 2027-01-02

### Novas Funcionalidades (Zoomable Stills & TV Management)
- **Visualizador de Stills com Zoom/Pinch:** Adicionado `ZoomableStillDialog` e `ZoomableImagePage` para visualiza��o em tela cheia, zoom por pin�amento/gestos e compartilhamento de cenas e artes de filmes e s�ries.
- **Servidor de Gerenciamento Local (TV):** Implementadas as bases do servidor HTTP local e endpoints de companion para Android TV.

## [0.3.43] - 2027-01-02

### Otimiza��es (startup, busca, dados, rede, downloads)
- **Startup/sync:** removido delay fixo de 1,5s no boot e eliminada sincroniza��o Stremio duplicada; sincroniza��es agora rodam em sequ�ncia ap�s a Home ficar pronta (timeout de seguran�a), reduzindo conten��o de rede/Room no in�cio.
- **Busca:** debounce/cancelamento ao digitar para evitar consultas redundantes e reduzir carga durante busca r�pida.
- **Downloads:** removidos unBlocking do reposit�rio de downloads (prefer�ncia Wi-Fi only e sanitiza��o de pasta), usando estado observado/cacheado para n�o bloquear threads.
- **Rede/DoH:** adicionado fallback DNS-over-HTTPS Quad9 (9.9.9.9) na resolu��o DoH para maior resili�ncia em redes inst�veis.
- **Banco local:** adicionados �ndices Room para consultas frequentes de watchlist/hist�rico/dropadas/artes personalizadas (migra��o incremental).
## [0.3.42] - 2027-01-02

### Otimizações e Novas Funcionalidades (Componentes 1, 3, 4, 5, 7)
- **1. Cache L1/L2 e Indexação Assíncrona de Addons:** Implementação de cache em memória e persistente em disco para manifestos e catálogos, com indexação assíncrona em background para reduzir latência e evitar gargalos na thread principal.
- **3. Pré-carregamento Adaptativo e Normalização de Ýudio (Player):** Adicionado suporte a adaptive pre-fetching de streams e equalização/normalização de áudio para maior estabilidade e clareza de diálogos.
- **4. Virtualização de EPG e Lembretes de Programação (Live TV):** Otimização da grade EPG com virtualização em Compose, parsing incremental de XMLTV e gerenciamento de lembretes/favoritos.
- **5. Fila de Sincronização Offline e Debounce (Sync):** Adicionada fila de ações pendentes para funcionamento offline-first em Supabase/Trakt/Simkl e debounce em eventos de scrobble.
- **7. Fallback DoH Adicional e Pool de Conexões (Rede):** Inclusão do Quad9 como endpoint DoH secundário de fallback e otimização do connection pool HTTP/2 para redes instáveis.

## [0.3.41] - 2026-12-31

### TV ao vivo baseada no EPG com busca de fontes sob demanda
- **Catálogo de canais reformulado:** passa a ser alimentado diretamente pelo guia EPG (XMLTV / JSON), eliminando o bulk-importing de centenas de milhares de linhas de playlists e resolvendo definitivamente os crashes de OutOfMemory (OOM) no refresh de fontes.
- **Busca de streams sob demanda e desduplicação:** ao selecionar um canal, o app busca nas listas M3U configuradas os streams correspondentes, com desduplicação automática de URLs repetidas entre diferentes listas.
- **Atualização de fontes padrão:** fontes Saimo desativadas removidas e URLs da Ramys migradas de `main` para `master`.

## [0.3.40] - 2026-12-31

### Correções e melhorias nos Syncs
- **Limpeza de linhas legadas de histórico:** registros de `playback_history` com IDs de formato antigo (que não eram reconhecidos pelo sync e ficavam como duplicatas não sincronizadas) são removidos durante a reconciliação integral, eliminando divergências persistentes entre aparelhos.
- **Cobertura total de capas/banners personalizados:** o sheet de prévia com trailer e os mosaicos de playlists passam a respeitar a arte personalizada sincronizada.

## [0.3.39] - 2026-12-31

### Correções e melhorias nos Syncs
- **Reconciliação completa única de watermarks:** primeira sincronização após a atualização faz um pull integral (versionado) de histórico, lista, dropadas e artes, recuperando registros antigos ficaram aquém de watermarks já avançados (séries `COMPLETED` e episódios removidos). Limite de paginação do histórico ampliado para cobrir bases grandes.
- **Convergência de "Assistindo" / "Maratonando":** com o histórico e a lista reconciliados, ambos os aparelhos passam a resolver o mesmo conjunto de séries em andamento.

## [0.3.38] - 2026-12-31

### Correções e melhorias nos Syncs
- **Convergência definitiva de dropadas e artes personalizadas:** `dropped_media` e `user_media_art` passam a ser consultados integralmente em cada ciclo de sincronização (sem depender de watermark incremental), garantindo que linhas com mesmo timestamp e conteúdo divergente sejam sempre reconciliadas com a nuvem entre os aparelhos.

## [0.3.37] - 2026-12-31

### Correções e melhorias nos Syncs
- **Convergência de capas/banners personalizados:** ao aplicar uma arte da nuvem, `poster_url`/`backdrop_url` nulos passam a limpar o slot correspondente (em vez de preservar uma capa antiga local), e a resolução de conflitos entre linhas limpas usa apenas timestamps mais recentes, eliminando divergências entre aparelhos após a sincronização.

## [0.3.36] - 2026-12-31

### Correções e melhorias nos Syncs
- **Sincronização de séries dropadas e capas/banners personalizados (Supabase):** convergência corrigida entre aparelhos com push de linhas `isDirty`,Pull incremental por watermark e re-pull no mesmo ciclo após aceitação na nuvem; erros `403 (42501)` de falta de `GRANT` agora aparecem com instrução clara no status de sincronização. Adicionado o script `supabase/fix_sync_grants.sql` para aplicar os privilégios/RLS de `dropped_media` e `user_media_art` no SQL Editor do Supabase.
- **Consistência "Assistindo" / "Maratonando":** Home e Biblioteca passam a usar a mesma resolução de séries em andamento (`WatchStateResolver` sobre todo o histórico + TMDB), eliminando a divergência em que a Biblioteca mostrava apenas 1 série.
- **Capas e banners personalizados em todo o app:** override aplicado também no hero carousel, detalhes, long-press, lista de reprodução e demais cards; capa e banner personalizados são independentes e atualizam em tempo real quando salvos ou sincronizados.

## [0.3.35] - 2026-12-30

### Correções e melhorias nos Syncs
- **Correção Crítica no Token Exchange do Simkl:** corrigida a URL do endpoint de troca de token OAuth do Simkl de `/oauth2/token` (`api.simkl.com`) para o endpoint oficial correto `https://simkl.com/oauth/token`, resolvendo o erro 404 e permitindo que o login e sincronização com o Simkl funcionem com sucesso.
- **Inclusão de Client Secret no Simkl OAuth:** adicionado o envio do `client_secret` no corpo da requisição de troca de token do Simkl.

## [0.3.34] - 2026-12-30

### Correções e melhorias nos Syncs
- **Correção da Integração com Simkl:** corrigidos os endpoints da API do Simkl (`/sync/add`, `/sync/remove`, `/tv/scrobble`, `/movies/scrobble`) e adicionado o parâmetro `client_secret` obrigatório na troca de token OAuth, permitindo que a autenticação e sincronização com o Simkl funcionem perfeitamente.

## [0.3.33] - 2026-12-30

### Novidades e melhorias
- **Restauração da Busca em Duas Fases (Prioridade de Dublados) com Timeout de Segurança:** restaurada a consulta prioritária de addons dublados PT-BR (como FrostStream) na Fase 1 quando a preferência de áudio está em "Dublado", garantindo que conteúdo dublado seja buscado primeiro. Adicionado um timeout de segurança de 8 segundos na Fase 1 para que, caso um addon dublado demore ou falhe, a Fase 2 execute imediatamente sem travamentos.
- **Detecção aprimorada de FrostStream:** garantida a marcação automática de FrostStream e variações como fonte dublada PT-BR.

## [0.3.32] - 2026-12-30

### Novidades e melhorias
- **Consulta simultânea de 100% das fontes (Fim da restrição de duas fases):** removida a gificação em duas fases que impedia addons como FrostStream de serem consultados caso a primeira fase retornasse resultados. Agora **todos** os addons Stremio e scrapers de plugins são consultados **em paralelo e simultaneamente** desde o primeiro instante (exatamente como no Stremio).
- **Preservação total de streams (Bypass de descarte estrito):** removido o filtro do MatchScorer que descartava streams com pontuação zero. Todos os streams retornados pelas fontes (incluindo FrostStream e Torrentio) são preservados e exibidos, com ordenação inteligente priorizando áudio dublado PT-BR no topo.

## [0.3.31] - 2026-12-30

### Novidades e melhorias
- **Resolução robusta de IMDb ID para lançamentos e filmes futuros (ex.: Supergirl 2026):** adicionado fallback inteligente por busca de título e ano quando o mapeamento externo direto não possui IMDb ID (`tt...`), garantindo que addons Stremio (como Torrentio) retornem fontes e streams com a mesma facilidade do Stremio oficial.
- **Depuração e refinamento de fontes dubladas:** melhorada a robustez na descoberta de IDs e consulta de fontes PT-BR em duas fases.

## [0.3.30] - 2026-12-30

### Novidades e melhorias
- **Séries Dropadas na Biblioteca e Detalhes:** adicionada indicação visual de "Abandonada" na tela de detalhes da série, além de um novo filtro "Dropadas" na aba Salvos da Biblioteca para listar todas as séries abandonadas.
- **Personalização de capas e banners multi-dispositivo:** corrigido o carregamento e observação de imagens customizadas (pós-edição e sincronização via Supabase/MediaArtRepository) em todos os cards de catálogo, grade da Biblioteca, tela inicial, histórico e busca.

## [0.3.29] - 2026-12-30

### Novidades e melhorias
- **Gerenciamento de Séries Dropadas na Tela de Detalhes:** adicionada a opção de abandonar (drop) ou restaurar séries no menu de contexto (long-press no botão assistido), disponível quando a série possui progresso parcial (pelo menos 1 episódio visto e não todos vistos), com sincronização automática via Supabase.

## [0.3.28] - 2026-12-30

### Novidades e melhorias
- **Busca de fonte específica na tela de fontes do player:** adicionado campo de busca rápida no topo da aba de fontes (`SourcesListContent`) para permitir filtrar e escolher facilmente uma fonte/servidor ou addon específico pelo nome ou resolução.

## [0.3.27] - 2026-12-30

### Corrigido e melhorado
- **Fachada única para mudanças de addons:** instalar/remover pela loja Stremio ou pelo gerenciador de plugins agora atualiza juntos AddonRepository, tombstones do Supabase e a conta Stremio — addons removidos em qualquer tela não voltam mais no próximo sync.
- **Ativar/desativar é apenas local:** o refresh periódico antes da leitura de streams passou a ser somente pull, e o push para o Stremio preserva addons desativados localmente (sem desinstalá-los da nuvem por acidente).
- **Busca de fonte específica na lista de fontes:** campo de pesquisa por nome, addon, resolução ou descrição na lista de fontes do player.

## [0.3.26] - 2026-12-30

### Corrigido e melhorado
- **Sincronização de Addons Stremio (Bidirecional corrigida):** corrigidos os problemas onde addons excluídos no Catflix não saíam da conta ou voltavam a aparecer após o sync, e onde addons removidos no Stremio reapareciam ao sincronizar no app. A sincronização agora utiliza um histórico de linha de base (`lastSyncedAddonUrls`) para distinguir corretamente remoções locais de adições e remoções remotas (fontes da verdade para desinstalações).

## [0.3.25] - 2026-12-30

### Novidades e melhorias
- **Séries Dropadas ("Dropar séries"):** adicionada a funcionalidade para dropar séries (ocultando-as de "Maratonando" e agrupando-as na Biblioteca). Gerenciável pela tela de detalhes (long press no botão assistido ou menu).
- **Invalidação automática de cache de imagens (Coil):** alteração de capas ou banners personalizados limpa o cache imediatamente.
- **Feedback tátil, cores dinâmicas e indicador de novo episódio:** haptic feedback aprimorado, tintas de vidro dinâmicas no player/detalhes e selo visual para novos episódios.

## [0.3.24] - 2026-12-30

### Corrigido e melhorado
- **Idioma avaliado por stream, não só pelo addon:** addons marcados como "podem ter dublado" (ex.: Torrentio, Sessão Fechada) deixaram de garantir que todos os seus resultados sejam PT-BR. Agora códigos e nomes de idioma (pt, pt-BR, ptbr, por, eng, en, fra, fr, es, spa, de, it, ja...), bandeiras (🇧🇷, 🇬🇧, 🇺🇸, 🇪🇸, 🇫🇷...) e dicas na URL são lidos de cada fonte individual.
- **Filtro e ordenação finais:** streams com idioma claramente estrangeiro ficam de fora do filtro "Português / Dublado" e são empurrados para o fim da lista mesmo quando vêm de um addon marcado, inclusive ao trocar para "Todos os idiomas" ou ordenar por tamanho/seeders. Regras manuais de classificação continuam tendo prioridade.
- **Torrents mais conservadores:** sem menção explícita a Brasil/PT/ptbr/dublado, releases torrent não são consideradas dubladas — ficam fora do filtro PT-BR e abaixo das fontes PT-BR confirmadas.
- Reconhecimento de áudio no player ampliado para códigos curtos e bandeiras, mantendo a expansão de DUAL/MULTI.

## [0.3.23] - 2026-12-30

### Corrigido e melhorado
- **Fontes dubladas PT-BR têm prioridade real:** a marca "conteúdo dublado" (automática ou marcada manualmente) agora é persistida no `addons.json` e sobrevive a reinícios/refresh; a detecção considera também a URL de configuração do addon (`audio=dublado`, `alternativo=dublado`) e addons brasileiros conhecidos, ignorando catálogos/legendas sem stream.
- **Busca em duas fases:** com preferência "Dublado (PT-BR)" ativa, o app consulta primeiro os addons marcados como fonte dublada e só busca nos demais (scrapers/legendados) se a primeira fase não trouxer nenhum stream. O perfil sincroniza o modo de áudio com o núcleo de busca.
- **Filtro de idioma das fontes:** abre em **Português / Dublado** quando o perfil pede dublado, com rótulos em português e correspondência por token de idioma (evita falsos positivos de substring), considerando também addons marcados como dublados.
- **Removida** a opção sem sentido "Prioridade de Fontes Dubladas" (`froststream,torrent,direct`) das configurações de reprodução e do player.

## [0.3.22] - 2026-12-30

### Corrigido e melhorado
- **Marcar anteriores como assistidos:** adicionada a opção no menu de toque longo (long-press) de episódios de séries para marcar o episódio atual e todos os anteriores como assistidos de uma só vez.

## [0.3.21] - 2026-12-30

### Corrigido e melhorado
- Seção **"Maratonando"** agora é ordenada por atividade mais recente (último episódio assistido/atualizado primeiro).

## [0.3.20] - 2026-12-30

### Corrigido e melhorado
- Seção **"Maratonando"** passou a derivar o estado "Assistindo" do histórico com o mesmo WatchStateResolver da tela de detalhes: entram todas as séries/anime com progresso de episódio que ainda não foram concluídas, independentemente de estarem ou não na watchlist com status WATCHING. Séries terminadas (todos os episódios lançados assistidos ou marcadas como concluídas) e filmes continuam fora.
- Corrigida a promoção automática do status da watchlist para WATCHING ao iniciar episódios: a consulta à watchlist deixou de depender de capa/banner em branco.

## [0.3.19] - 2026-12-30

### Corrigido e melhorado
- Removidos EmbedProviders.kt e todo o uso de provedores embed em StreamsRepository.kt (os links/padrões foram guardados em TODO.md para referência futura).
- Seção **"Maratonando"** restringida a séries/anime com episódio em progresso (ou status WATCHING na watchlist), excluindo filmes e séries já finalizadas.

## [0.3.18] - 2026-12-30

### Corrigido e melhorado
- Seção **"Maratonando"** na Home agora considera apenas séries/anime em andamento (histórico de episódios/séries + watchlist "assistindo"), exclui filmes e ignora itens marcados como concluídos na watchlist.
- Configurações de fontes ao vivo: o seletor de **formato do guia** deixa de aparecer quando o tipo da fonte é M3U (fica visível apenas para fontes do tipo Guia).
- Links de provedores embed (teste) removidos do código e guardados em TODO.md para referência futura.

## [0.3.17] - 2026-12-30

### Corrigido e melhorado
- Removida a linha e o brilho da borda inferior da barra de cabeçalho (topbar) ao rolar ou arrastar para baixo na tela inicial (Home) e demais telas.

## [0.3.16] - 2026-12-30

### Corrigido e melhorado
- Bump versionCode to 37 and versionName to 0.3.16
- Various improvements and bug fixes across the app

## [0.3.15] - 2026-12-30

### Corrigido e melhorado
- Ajustado o filtro da seção **"Maratonando"** para incluir séries cujos episódios foram marcados como assistidos (`isCompleted = true`), promovendo também automaticamente o status da watchlist para `"WATCHING"` ao iniciar episódios de uma série.

## [0.3.14] - 2026-12-30

### Corrigido e melhorado
- Adicionadas 5 cores distintas e vibrantes para as ações da tela de detalhes: Laranja para "Assistindo", Azul celeste para "Minha lista", Roxo para "Em playlist", Verde esmeralda para "Assistido" e Rosa/Vermelho para "Favorito".

## [0.3.13] - 2026-12-30

### Corrigido e melhorado
- Fixada a altura da seção de episódios no carrossel (`LazyRow` e cards) em exatas 3 linhas quando colapsada e trancada na altura máxima da sinopse expandida (`HorizSummaryExpandedLines`) assim que qualquer card é expandido. Isso elimina o efeito de salto e evita que a seção de trailers abaixo se desloque ao rolar o carrossel horizontalmente.

## [0.3.12] - 2026-12-30

### Corrigido e melhorado
- Ajustada a altura fixa das sinopses no modo carrossel para 3 linhas quando colapsadas, expandindo para uma altura uniforme em todo o *shelf* ao expandir (evitando efeito de salto ao rolar para o lado).
- Corrigido o cálculo de estados de séries para considerar apenas episódios finalizados (`isFinished`), garantindo que a remoção do progresso retorne corretamente para o estado "Não assistido" e permitindo transições corretas nos 3 estados.

## [0.3.11] - 2026-12-30

### Corrigido e melhorado
- Corrigida a expansão de sinopses no modo carrossel de episódios para exibir o texto completo sem limite de linhas.
- Ajustados os rótulos de estado de séries (Não assistido, Assistindo, Assistido) e reformulado o pop-up de toque longo (longpress) utilizando o design frosted-glass (`VelvetAlertDialog`).
- A seção de séries em acompanhamento na Home foi renomeada para **"Maratonando"** e agora agrega corretamente tanto itens da watchlist quanto histórico ativo de reprodução de séries.

## [0.3.10] - 2026-12-30

### Corrigido e melhorado
- Traduzido "Want to watch" para "Quero ver" em português do Brasil.
- No modo carrossel de episódios, clicar na sinopse de um episódio de série agora expande o texto completo.
- Botão de marcar como assistido para séries ganhou 3 estados (não assistido -> assistindo -> assistido) baseados na contagem de episódios vistos, com suporte a longpress para transição interativa (com restrição correta quando 0 episódios foram vistos).
- Adicionada a seção "Assistindo" para séries em acompanhamento na tela inicial, logo abaixo de "Continuar assistindo".

## [0.3.9] - 2026-12-30

### Corrigido e melhorado
- Título, sinopse/detalhes e botões de ação do hero banner na tela inicial (Home) agora aparecem centralizados.

## [0.3.8] - 2026-12-29

### Corrigido e melhorado
- Atualização IPTV agora trata falhas de parsing, rede e banco por fonte sem deixar exceções escaparem do fluxo da tela; erros inesperados são exibidos no estado da tela e registrados no log. Downloads de fontes também têm limite de tamanho para reduzir risco de esgotar a memória.
- O botão de séries agora completa todos os episódios com um toque quando a série está em andamento e limpa todos quando já está concluída. Long press abre ações para marcar ou desmarcar todos.
- Reprodução automática respeita a ordenação de idioma dublado/original também nas fontes pré-carregadas e aguarda brevemente mais resultados quando a preferência é dublado, sem deixar a pontuação de qualidade ignorar a preferência de áudio.
- Lista de canais ao vivo ganhou linhas em estilo de guia IPTV, com numeração, destaque do canal atual e melhor leitura da programação; o player inicia com menos espera e mantém buffer de recuperação maior.

## 0.3.6

- **Regra de versionamento atualizada:** especificada formalmente a regra de que o 3º número da versão (`versionName`) pode ir até 99 de forma contínua (ex.: `0.3.9` → `0.3.10` ... `0.3.99`) antes de subir o número do meio.

## 0.3.5

- **Correção na personalização de imagens (capa vs banner):** corrigido o comportamento do personalizador de imagens na tela de detalhes. A escolha de capa (poster) agora afeta corretamente a capa, enquanto o banner (backdrop) permanece como a imagem de fundo do hero banner na tela de detalhes.

## 0.3.4

- **Ýcone de lista no hero banner:** o ícone de tique (checkmark) indicando que o título já está na watchlist no hero banner da home foi alterado de vermelho para azul (`#7DD3FC`), mantendo consistência com o restante da interface.

## 0.3.3

- **Estado "Assistindo" derivado do progresso:** o botão "Marcar como assistido" agora usa 3 estados (não assistido / assistindo / já assistido) calculados a partir do histórico de playback, sem gravar "WATCHING" na watchlist. Série ganha o terceiro estado automaticamente quando há episódio assistido; clique no botão completa todos episódios restantes. Filmes apenas alternam entre assistido/não assistido, sem exibir "assistindo" manualmente. O ícone do botão muda para olho (Eye Off / Eye / Eye Filled).
- **Watchlist ("Minha lista") simplificada:** a categoria "Assistindo" foi removida da aba de seleção. Agora exibe apenas "Quero ver" (toggle) e "Adicionar a uma playlist". Tocar no item já selecionado remove-o da lista.
- **Hero banner sem tique indevido:** como "Assistindo" não grava mais linha na watchlist, títulos já assistidos deixam de aparecer marcados no herobanner por conta de status derivado. O badge de "Quero ver" aparece apenas para títulos manualmente adicionados à lista.
- **Ýcone de olho com 3 estados:** o botão de assistido na tela de detalhes passou a usar `Eye` (não assistido), `EyeWatching` (assistindo) e `EyeFilled` (já assistido), substituindo o antigo `CheckCircle`.
- **Biblioteca e Simkl ajustados:** as abas de "Assistindo" agora derivam exclusivamente do progresso em `playback_history`; remover "Assistindo" limpa apenas o progresso, mantendo a manual list intacta. `moveToWatching` agora encaminha para `TO_BE_WATCHED` (listagem) em vez de gravar `WATCHING` na coluna.
- **Migração segura:** linhas `status = 'WATCHING'` antigas na watchlist são removidas na migração; o estado passa a ser puramente derivado, eliminando desincronia entre playback e lista.

## 0.3.2

- **Estatísticas para Nerds expandidas e roláveis no player:** o overlay de estatísticas técnicas agora é totalmente rolável e exibe dados detalhados divididos por categorias (Vídeo com resolução base/final, FPS, codecs e upscaling; Ýudio com idioma, canais e taxa de amostragem; Rede/Conexão com bitrate, buffer, provedor e dados P2P/torrent; Sistema e Memória com ABI, arquitetura e uso de RAM).

## 0.3.1

- **Hero banner clicável na Home:** ao clicar na imagem ou fundo do hero banner na tela inicial, o app agora abre diretamente a página de detalhes do título.
- **Sinopse completa e alinhada à esquerda na tela de detalhes:** a sinopse na tela de detalhes agora é exibida por completo por padrão (sem truncamento em 2 linhas) e com o texto alinhado à esquerda (sem centralização).

## 0.3.0

- **Player VOD reformulado:** o botão de Cast ficou no topo, o PiP foi movido para a barra inferior e o botão de expandir opções foi removido — todas as opções (áudio, legendas, qualidade, fontes, episódios, ajustes, PiP, upscale, estatísticas e info) ficam sempre visíveis. O botão duplicado de player externo foi removido.
- **Upscaling e Estatísticas para Nerds no player:** botão na barra inferior para alternar o algoritmo de upscaling em tempo real (Desligado, Bicúbico, Lanczos-3, Spline36, CAS Saimo e FSR 1.0) e botão de estatísticas com resolução do vídeo/tela, FPS, codecs, bitrate, buffer, quadros perdidos, provedor e modo de upscaling.
- **Sincronização automática de legendas pelo áudio:** implementada e integrada ao player com modos Automático e Manual, análise do envelope de energia do áudio (incluindo segmentos HLS), refinamento em duas passadas com pontuação F1 e botão "Sincronizar agora" no painel de legendas.
- **Correção: capas e banners personalizados:** o seletor agora usa o proxy TMDB sem chave (mesmo usado no restante do app), o botão do topo usa ícone de pincel, o ID canônico do título é usado para salvar/observar a personalização, "Remover" restaura a arte original e a capa/banner personalizados não são mais cobertos pelo trailer ambiente.

## 0.2.0

- **Nuvio Plugin Library na loja:** Adicionado `https://nuvio-plugin-library.vercel.app/` como fonte de addons de Stremio/Nuvio na loja integrada do aplicativo.
- **Suporte a listas de filmes/séries do Saimo:** Adicionado suporte a catálogos no formato Saimo para filmes e séries, com pré-importação das listas **Saimo - Mix Canais** (`https://mix-canais.pages.dev/`) e **Saimo - Mix Filmes & Séries** (`https://mix-filmes.pages.dev/`).

## 0.1.11

- **Estado "Assistindo" no botão de marcação e ícone de olho com 3 estados:** O estado "Assistindo" foi movido de "Minha lista" para o botão de marcar como assistido (terceiro estado do botão para séries com pelo menos um episódio assistido). O símbolo de assistido foi atualizado para um ícone de olho com três estados distintos: olho cortado/vazado para não assistido, olho aberto para assistindo, e olho preenchido para já assistido.

## 0.1.10

- **Herobanner e lista de assistidos:** Filmes e séries já assistidos (presentes na lista de assistidos / concluídos) não aparecem mais como "ticados" no herobanner principal. O indicador de salvamento/marcado no herobanner agora aparece apenas quando o título está na watchlist (para ver/assistindo) ou em alguma playlist personalizada.

## 0.1.9

- **Direção e criação clicáveis na tela de detalhes:** os nomes de direção (filmes) e criação (séries) agora abrem o mesmo diálogo do elenco, com foto, biografia e os outros trabalhos da pessoa. O toque é indicado por um sublinhado sutil no nome.
- **Equipe técnica com foto no elenco:** diretores, roteiristas, produtores e diretores de fotografia aparecem na galeria de elenco com o cargo e passam a abrir o diálogo de detalhes da pessoa.

## 0.1.8

- **Sinopse completa na página de detalhes:** A sinopse dos conteúdos na tela de detalhes agora é exibida por completo por padrão, sem limite de 3 linhas nem botão de expandir/recolher.

## 0.1.7

- **Fotos e Créditos de Diretores e Roteiristas na Tela de Detalhes:** Diretores, roteiristas e criadores agora aparecem na galeria de elenco com foto e cargo. Ao clicar em qualquer membro da equipe técnica ou do elenco, o diálogo de detalhes exibe os outros trabalhos separados por categoria (Atuação, Direção, Roteiro, etc.).

## 0.1.6

- **Imagens personalizadas (capa e banner):** novo botão de pincel no topo da tela de detalhes permite escolher uma capa (poster) ou um banner (fundo) entre as imagens do TMDB ou remover a personalização. A escolha é salva no Supabase (tabela `user_media_art`) e aplicada antes das imagens da API/TMDB, valendo em qualquer aparelho após o login; há cache local para uso offline.
- **Botão de transmissão no topo do Home:** o ícone de cast passou da tela de detalhes para o cabeçalho do Home, ao lado do logotipo CATFLIX, e abre o painel de TV para pareamento e controle remoto.
- **Sinopse sempre expandida:** a descrição na tela de detalhes não exige mais toque para abrir por completo.

## 0.1.5

- **Upscaling de Vídeo para Resolução Nativa da Tela:** Adicionada a opção de upscaling em **Configurações → Reprodução**, permitindo redimensionar conteúdos antigos (ex.: 480p) para a resolução nativa da tela (1080p/4K) utilizando algoritmos clássicos de alta qualidade (Bilinear, Nearest, Bicúbico, Lanczos-2, Mitchell, Lanczos-3, Spline16, Spline36, CAS, CAS SaimoTV e FSR 1.0).

## 0.1.4

- **Correção: Suporte a fontes embed (VidSrc e similares):** Fontes embed agora são resolvidas automaticamente antes da reprodução usando o resolvedor headless. O player captura o stream real (m3u8/mpd/mp4) a partir da página embed, permitindo reprodução de fontes que antes apareciam na lista mas não rodavam.

## 0.1.3

- **Correção: Player agora respeita preferência de áudio dublado (PT-BR):** Quando o usuário marca "Dublado" nas configurações de reprodução, o player agora prioriza fontes com áudio dublado e evita abrir fontes apenas legendadas sem tentar primeiro as fontes dubladas configuradas.
- **Correção: Filtro de idioma na tela de seleção de fontes:** O filtro "Português" agora usa correspondência de tokens completos em vez de substring, reduzindo a aparição de conteúdo em inglês ao selecionar Português.
- **Melhoria: Pontuação de áudio na inicialização:** Fontes com áudio dublado recebem bônus de 260 pontos no ranqueamento inicial quando a preferência está ativada, garantindo que o vídeo abra dublado quando possível.

## 0.1.2

- **Opções de marcação no long-press de séries e temporadas:** Quando uma série ou temporada possui episódios assistidos e não assistidos (estado misto), o menu de long-press agora oferece simultaneamente as opções para marcar todos os episódios como assistidos e desmarcar todos os episódios como assistidos.

## 0.1.1

- **Priorização e filtro de fontes dubladas (PT-BR):** A busca por fontes agora prioriza automaticamente conteúdos dublados (PT-BR) para todos os provedores (tanto addons Stremio quanto scrapers de plugins JavaScript) quando a preferência de áudio está em "Dublado". Adicionado suporte completo a marcação de dublagem em scrapers de plugins.
- **Filtro por fontes e tela expandida:** A tela de seleção de fontes (player e downloads) agora possui um filtro rápido por fontes/add-ons/scrapers e teve sua altura máxima expandida para exibir mais informações simultaneamente.

## 0.1.0

- **Nuvio Plugin Library na loja de addons:** nova aba **Nuvio Plugins** na loja, com o catálogo comunitário de https://nuvio-plugin-library.vercel.app/ (repositórios de provedores JavaScript). Cada provedor mostra autor, quantidade de scrapers e tags de idioma vindas da tabela comunitária e de `contentLanguage` dos manifests; os filtros por idioma (incluindo **PT-BR**) permitem encontrar repositórios em português ou multilíngues com suporte a PT-BR. Instalação/remoção do repositório em um toque, com atalho para escolher scrapers individualmente.

## 0.0.8

- **Abertura de detalhes pelo hero banner:** clicar no poster/fundo do hero banner agora abre diretamente a página de detalhes do conteúdo.
- **Classificação correta de addons:** a detecção automática de conteúdo dublado (PT-BR) agora é restrita exclusivamente a addons de stream (removendo falsos positivos em addons de legenda e catálogos na loja e nos instalados).

## 0.0.7

- **Correção do build de release:** o R8 falhava ao gerar o APK com `Missing class org.kxml2.io.KXmlParser` (usado pelo guia EPG). Adicionadas regras de ProGuard para `org.kxml2` e `org.xmlpull`, que no Android já vêm do framework. O APK de release volta a ser gerado e publicado.

## 0.0.6

- **Conteúdo dublado (PT-BR) automático:** cada addon agora pode ser marcado como fornecedor de conteúdo dublado. O Catflix detecta automaticamente pelo nome/descrição (dublado, dublagem, brasil, brasileiro, nacional, português, pt-br, froststream) e você pode corrigir com um toque — na aba **Plugins → Addons** e no selo **DUB** do carrossel, grade, lista e detalhes da loja. Com a preferência de áudio em "Dublado", as fontes desses addons vão para o topo e o vídeo já abre dublado, sem escolha manual.
- **Loja de addons com catálogo completo:** a loja passou a usar os diretórios da comunidade Harbor (community, official e coleção oficial), saindo das 2 entradas fixas para mais de 100 addons disponíveis. `stremio-addons.net` continua como fonte complementar.

## 0.0.5

- **Tela de canais reformulada:** não força mais modo paisagem; a navbar continua visível e se oculta apenas ao rolar a lista. Em pé, mini player fixo no topo com guia compacto e lista de canais embaixo. Deitado, lista de canais à esquerda e mini player no topo direito com sinopse e programação do canal selecionado abaixo.

## 0.0.4

- **Biblioteca Stremio automática:** ao abrir o app e ao voltar para o app, o Catflix sincroniza addons + biblioteca Stremio (watchlist/progresso/assistidos). Progresso de reprodução é enviado para o Stremio ao salvar; mudanças na watchlist agendam sync da biblioteca Stremio.

## 0.0.3

- **Sync de addons mais automático:** instalar/remover addon no Catflix agenda envio para o Stremio (além do Supabase). Ao abrir um conteúdo para assistir, a lista de addons é atualizada da conta Stremio antes de ler os streams (com intervalo mínimo, sem travar a reprodução em caso de falha).

## 0.0.2

- **Correção crítica (sync Stremio):** o envio da coleção não regrava mais manifestos incompletos (faltava `resources`/catálogos/prefixos/behaviorHints), o que corrompia a conta e fazia o Stremio falhar com `result.addons[0].manifest: missing field 'resources'`. O sync agora só lê/envia addons com manifesto válido e nunca empurra entrada sem `resources`.

## 0.0.1

- **Addons padrão (somente Euthopiar):** instalação nova mantém apenas **Nuvio Catalog** e **OpenSubtitles v3**; removida a migração legada que reimportava/regrava addon Froststream automaticamente.
- **Sync de addons Stremio mais seguro:** a sincronização não remove mais addons locais com base na nuvem, não reenviará addon sem manifesto válido, evita duplicatas e não sobrescreve a coleção remota quando não há addon local válido para enviar (reduz risco de corromper a conta).

## 1.1.49

- **Addons Stremio Pré-importados (Euthopiar):** Mantidos apenas os addons pré-importados originais do Euthopiar (**Nuvio Catalog** e **OpenSubtitles v3**), removendo os demais da lista padrão.
- **Menu de Opções nos Cards de Episódios:** Os três pontinhos nos cards e linhas de episódios agora abrem diretamente o menu completo de ações (idêntico ao long-press) para marcar/desmarcar episódios, temporadas ou séries inteiras.

## 1.1.48

- Various bug fixes and improvements





