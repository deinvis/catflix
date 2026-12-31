#!/usr/bin/env python3
"""
Simple Python test to verify Catflix embed URL generation.
This mirrors the EmbedProviders.kt functionality for testing purposes.
"""

import sys
from typing import Callable, List, Tuple


class EmbedProvider:
    """Mirrors the Kotlin data class EmbedProvider"""
    def __init__(self, id: str, name: str, movie_url: Callable[[int], str], episode_url: Callable[[int, int, int], str]):
        self.id = id
        self.name = name
        self.movie_url = movie_url
        self.episode_url = episode_url


def simple(id: str, name: str, movie: Callable[[int], str], episode: Callable[[int, int, int], str]) -> EmbedProvider:
    """Mirrors the Kotlin object EmbedProviders.simple"""
    return EmbedProvider(id=id, name=name, movie_url=movie, episode_url=episode)


# Define providers directly (mirrors EmbedProviders.all)
PROVIDERS = [
    simple("cinesrc", "CineSrc",
           lambda tmdb_id: f"https://cinesrc.st/embed/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://cinesrc.st/embed/tv/{tmdb_id}?s={s}&e={e}"),
    simple("vidsrc_sh", "VidSrc.sh",
           lambda tmdb_id: f"https://vidsrc.sh/embed/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://vidsrc.sh/embed/tv/{tmdb_id}/{s}/{e}"),
    simple("vidsrc_to", "VidSrc.to",
           lambda tmdb_id: f"https://vidsrc.to/embed/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://vidsrc.to/embed/tv/{tmdb_id}/{s}/{e}"),
    simple("vidfast", "VidFast",
           lambda tmdb_id: f"https://vidfast.vc/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://vidfast.vc/tv/{tmdb_id}/{s}/{e}"),
    simple("vidlink", "VidLink",
           lambda tmdb_id: f"https://vidlink.pro/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://vidlink.pro/tv/{tmdb_id}/{s}/{e}"),
    simple("vidsrc_pm", "VidSrc.pm",
           lambda tmdb_id: f"https://vidsrc.pm/embed/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://vidsrc.pm/embed/tv/{tmdb_id}/{s}/{e}"),
    simple("e2embed_skin", "2Embed.skin",
           lambda tmdb_id: f"https://www.2embed.skin/embed/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://www.2embed.skin/embedtv/{tmdb_id}&s={s}&e={e}"),
    simple("e2embed_cc", "2Embed.cc",
           lambda tmdb_id: f"https://www.2embed.cc/embed/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://www.2embed.cc/embedtv/{tmdb_id}&s={s}&e={e}"),
    simple("autoembed", "AutoEmbed",
           lambda tmdb_id: f"https://autoembed.co/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://autoembed.co/tv/{tmdb_id}-{s}-{e}"),
    simple("moviesapi", "MoviesAPI",
           lambda tmdb_id: f"https://moviesapi.to/movie/{tmdb_id}",
           lambda tmdb_id, s, e: f"https://moviesapi.to/tv/{tmdb_id}-{s}-{e}"),
    simple("frembed", "Frembed",
           lambda tmdb_id: f"https://frembed.icu/api/film.php?id={tmdb_id}",
           lambda tmdb_id, s, e: f"https://frembed.icu/api/serie.php?id={tmdb_id}&sa={s}&epi={e}"),
    simple("primesrc", "PrimeSrc",
           lambda tmdb_id: f"https://primesrc.me/embed/movie?tmdb={tmdb_id}",
           lambda tmdb_id, s, e: f"https://primesrc.me/embed/tv?tmdb={tmdb_id}&season={s}&episode={e}")
]

def generate_embed_urls(tmdb_id: int) -> List[Tuple[str, str]]:
    """
    Generates embed URLs for all providers, mirroring EmbedProviders.all
    Returns list of (provider_name, url) tuples
    """
    results = []
    for provider in PROVIDERS:
        movie_url = provider.movie_url(tmdb_id)
        episode_url = provider.episode_url(tmdb_id, 1, 1)  # Example: season 1, episode 1
        results.append((provider.name, movie_url))
        results.append((f"{provider.name} (EP)", episode_url))

    return results


def test_with_tmdb_id(tmdb_id: int = 13965) -> None:  # Example: The Matrix
    """Test with a sample TMDB ID (The Matrix)"""
    print(f"\n=== Testing Embed URLs with TMDB ID: {tmdb_id} ===\n")

    urls = generate_embed_urls(tmdb_id)

    print(f"{'Provider':<25} | {'Movie URL'}")
    print("-" * 80)
    for name, url in urls:
        # Only show movie URLs for brevity, but both are generated
        if "embed/movie" in url or "embed/movie?" in url:
            print(f"{name:<25} | {url}")

    print(f"\nTotal providers tested: {len(PROVIDERS)}")
    print(f"Total URLs generated: {len(urls)}")


if __name__ == "__main__":
    # Use The Matrix (TMDB ID: 13965) as example
    # You can change this to any TMDB movie ID
    test_tmdb_id = int(sys.argv[1]) if len(sys.argv) > 1 else 13965
    test_with_tmdb_id(test_tmdb_id)