# Changelog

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