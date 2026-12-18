package io.streaxxio.app.domain

import com.lagradost.cloudstream3.AnimeSearchResponse
import com.lagradost.cloudstream3.DubStatus
import com.lagradost.cloudstream3.Episode
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.TvType
import io.streaxxio.app.data.AnimeAudio

/**
 * Audio-language policy for anime, driven by Settings ▸ Anime audio.
 * Only Anime / AnimeMovie / OVA results are filtered — movies and series in
 * other languages are never touched.
 */
object DubFilter {

    private val animeTypes = setOf(TvType.Anime, TvType.AnimeMovie, TvType.OVA)

    /** "dub-ish" markers in a title. Language names only count when they look like a dub tag. */
    private val DUB_ONLY = Regex(
        """\(\s*dub\b|\bdubbed\b|\bdual[\s-]?audio\b|\bmulti[\s-]?audio\b|\bmulti[\s-]?sub\b|\bhindi\s*dub\b|\benglish\s*dub\b|\btamil\s*dub\b|\btelugu\s*dub\b|\burdu\s*dub\b""",
        RegexOption.IGNORE_CASE
    )
    private val SUB_ONLY = Regex("""\(\s*sub\b|\benglish\s*sub\b|\braw\b""", RegexOption.IGNORE_CASE)

    fun isAnime(sr: SearchResponse): Boolean {
        val t = sr.type ?: return false
        return t in animeTypes
    }

    fun keep(sr: SearchResponse, audio: AnimeAudio): Boolean {
        if (audio == AnimeAudio.BOTH) return true
        if (!isAnime(sr)) return true

        if (sr is AnimeSearchResponse) {
            val ds = sr.dubStatus
            if (ds != null && ds.isNotEmpty()) {
                return when (audio) {
                    AnimeAudio.DUBBED -> DubStatus.Dubbed in ds
                    AnimeAudio.SUBBED -> DubStatus.Subbed in ds
                    AnimeAudio.BOTH -> true
                }
            }
        }

        val name = sr.name ?: return audio != AnimeAudio.DUBBED
        val dubMarked = DUB_ONLY.containsMatchIn(name)
        val subMarked = SUB_ONLY.containsMatchIn(name)
        return when (audio) {
            AnimeAudio.DUBBED -> dubMarked || looksLikeLanguageDub(name)
            AnimeAudio.SUBBED -> subMarked || !dubMarked
            AnimeAudio.BOTH -> true
        }
    }

    /** "Hindi", "Tamil"… standalone on an anime title usually means a language dub. */
    private fun looksLikeLanguageDub(name: String): Boolean =
        Regex(
            """\b(hindi|tamil|telugu|kannada|malayalam|bengali|marathi|punjabi|urdu|indonesian|spanish|french|german|portuguese|russian|arabic)\b""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(name)

    fun filter(items: List<SearchResponse>, audio: AnimeAudio): List<SearchResponse> =
        if (audio == AnimeAudio.BOTH) items else items.filter { keep(it, audio) }

    /** Episode list for the requested audio track, preferring it over the other. */
    fun pickEpisodes(
        episodes: Map<DubStatus, List<Episode>>,
        audio: AnimeAudio,
    ): Pair<DubStatus?, List<Episode>> {
        if (episodes.isEmpty()) return null to emptyList()
        val order = when (audio) {
            AnimeAudio.DUBBED -> listOf(DubStatus.Dubbed, DubStatus.Subbed)
            AnimeAudio.SUBBED -> listOf(DubStatus.Subbed, DubStatus.Dubbed)
            AnimeAudio.BOTH -> episodes.keys.sortedByDescending { it.id }.toList()
        }
        for (status in order) {
            val list = episodes[status]
            if (!list.isNullOrEmpty()) return status to list
        }
        val first = episodes.entries.first()
        return first.key to first.value
    }

    fun availableStatuses(episodes: Map<DubStatus, List<Episode>>): List<DubStatus> =
        episodes.filterValues { it.isNotEmpty() }.keys.sortedByDescending { it.id }
}
