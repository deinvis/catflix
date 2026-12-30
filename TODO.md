# TODO (futuro)

## Fontes embed (removidas do código em 0.3.19)

Links/padrões de provedores embed que existiam em `core/src/main/java/com/catflix/core/streams/EmbedProviders.kt` e `test_player.py` (ambos removidos). Guardados aqui caso um dia valha a pena implementar um player/scraper dedicado para eles, sem depender de WebView/iframe.

- cinesrc (CineSrc): `https://cinesrc.st/embed/movie/{tmdb_id}` | `https://cinesrc.st/embed/tv/{tmdb_id}?s={season}&e={episode}`
- vidsrc_sh (VidSrc.sh): `https://vidsrc.sh/embed/movie/{tmdb_id}` | `https://vidsrc.sh/embed/tv/{tmdb_id}/{season}/{episode}`
- vidsrc_to (VidSrc.to): `https://vidsrc.to/embed/movie/{tmdb_id}` | `https://vidsrc.to/embed/tv/{tmdb_id}/{season}/{episode}`
- vidfast (VidFast): `https://vidfast.vc/movie/{tmdb_id}` | `https://vidfast.vc/tv/{tmdb_id}/{season}/{episode}`
- vidlink (VidLink): `https://vidlink.pro/movie/{tmdb_id}` | `https://vidlink.pro/tv/{tmdb_id}/{season}/{episode}`
- vidsrc_pm (VidSrc.pm): `https://vidsrc.pm/embed/movie/{tmdb_id}` | `https://vidsrc.pm/embed/tv/{tmdb_id}/{season}/{episode}`
- e2embed_skin (2Embed.skin): `https://www.2embed.skin/embed/{tmdb_id}` | `https://www.2embed.skin/embedtv/{tmdb_id}&s={season}&e={episode}`
- e2embed_cc (2Embed.cc): `https://www.2embed.cc/embed/{tmdb_id}` | `https://www.2embed.cc/embedtv/{tmdb_id}&s={season}&e={episode}`
- autoembed (AutoEmbed): `https://autoembed.co/movie/tmdb/{tmdb_id}` | `https://autoembed.co/tv/tmdb/{tmdb_id}-{season}-{episode}`
- moviesapi (MoviesAPI): `https://moviesapi.to/movie/{tmdb_id}` | `https://moviesapi.to/tv/{tmdb_id}-{season}-{episode}`
- frembed (Frembed): `https://frembed.icu/api/film.php?id={tmdb_id}` | `https://frembed.icu/api/serie.php?id={tmdb_id}&sa={season}&epi={episode}`
- primesrc (PrimeSrc): `https://primesrc.me/embed/movie?tmdb={tmdb_id}` | `https://primesrc.me/embed/tv?tmdb={tmdb_id}&season={season}&episode={episode}`
