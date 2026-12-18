package io.streaxxio.app.repos

/**
 * The only content sources this app ships with: CloudStream repositories.
 * A CloudStream repo is a `repo.json` manifest that points at one or more
 * `pluginLists` (`plugins.json` arrays of `.cs3` plugin descriptors) — the
 * exact format CloudStream itself consumes, nothing else is supported.
 */
object DefaultRepos {
    data class Entry(val name: String, val url: String)

    val all: List<Entry> = listOf(
        // Official CloudStream repository (YouTube, Dailymotion, Twitch, IPTV-org…)
        Entry(
            "CloudStream Official",
            "https://raw.githubusercontent.com/recloudstream/extensions/master/repo.json"
        ),
        // Huge multi-language repo: movies, TV and a large anime catalog
        // (AnimeSalt/Anichi/AnimeCloud/AnimePahe… with multi-language dub tracks)
        Entry(
            "Phisher Repo",
            "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json"
        ),
        // Anime + movies/TV, includes Animedubhindi / RaghavAnime dubbed feeds
        Entry(
            "Raghav Repo",
            "https://raw.githubusercontent.com/KSHITIJ8473/raghav/builds/repo.json"
        ),
        // Hindi/English/Tamil/Telugu + explicitly dubbed & dual-audio content
        Entry(
            "Indflix",
            "https://raw.githubusercontent.com/dipender98/Indflix/builds/repo.json"
        ),
        // Movies, TV series and anime, English focused
        Entry(
            "FLUMMOX Repo",
            "https://raw.githubusercontent.com/FlummoxGamer/FLUMMOX-Repo/builds/repo.json"
        ),
        // English + Hindi movies/TV (CineStream, MoviesDrive, VegaMovies…)
        Entry(
            "CSX Repo",
            "https://raw.githubusercontent.com/SaurabhKaperwan/CSX/builds/CS.json"
        ),
        // Global mixed catalog incl. anime (AniUnity, AnimeSaturn…)
        Entry(
            "doGior's Had Enough",
            "https://raw.githubusercontent.com/doGior/doGiorsHadEnough/refs/heads/builds/repo.json"
        ),
        // Hindi/English/regional movies & series + anime & K-drama providers
        Entry(
            "Hungrysturdy",
            "https://raw.githubusercontent.com/techmind09/hungrysturdy/main/repo.json"
        ),
    )
}
