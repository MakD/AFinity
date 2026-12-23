package com.makd.afinity.data.repository.curated

import com.makd.afinity.data.manager.SessionManager
import com.makd.afinity.data.models.curated.CuratedListEntry
import com.makd.afinity.data.models.curated.WikidataAwardList
import com.makd.afinity.data.models.wikidata.SparqlValue
import com.makd.afinity.data.network.WikidataApiService
import com.makd.afinity.data.repository.PreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import timber.log.Timber

@Singleton
class WikidataListFetcher
@Inject
constructor(
    private val wikidataApiService: WikidataApiService,
    private val preferencesRepository: PreferencesRepository,
    private val sessionManager: SessionManager,
) {

    suspend fun isAvailable(): Boolean {
        val session = sessionManager.currentSession.value ?: return false
        return preferencesRepository.getWikidataEnabled(
            session.serverId,
            session.userId.toString(),
        )
    }

    suspend fun fetch(list: WikidataAwardList): List<CuratedListEntry>? {
        if (!isAvailable()) return null
        val awardYears = HashMap<String, Int?>()
        for (query in winnerQueries(list)) {
            val rows = run(query) ?: return null
            rows.forEach { row ->
                val film = row["film"].entityId() ?: return@forEach
                val year = row["year"]?.value?.toIntOrNull()
                awardYears[film] = listOfNotNull(awardYears[film], year).maxOrNull()
            }
        }

        val winners = mutableListOf<Winner>()
        for (batch in awardYears.keys.sorted().chunked(DETAIL_BATCH)) {
            val rows = run(detailQuery(batch)) ?: return null
            rows.mapNotNullTo(winners) { row -> row.toWinner(awardYears) }
        }
        return winners
            .sortedWith(compareByDescending<Winner> { it.awardYear }.thenBy { it.entry.title })
            .map { it.entry }
            .distinctBy { it.imdbId ?: CuratedListParser.tmdbKey(it.tmdbId, it.isSeries) }
            .takeIf { it.isNotEmpty() }
    }

    private suspend fun run(query: String): List<Map<String, SparqlValue>>? {
        repeat(ATTEMPTS) { attempt ->
            try {
                return wikidataApiService.queryPost(query).results.bindings
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Wikidata list query failed (attempt ${attempt + 1})")
                if (e is HttpException && e.code() == HTTP_TOO_MANY_REQUESTS) return null
                if (attempt < ATTEMPTS - 1) delay(RETRY_DELAY)
            }
        }
        return null
    }

    private fun Map<String, SparqlValue>.toWinner(awardYears: Map<String, Int?>): Winner? {
        val film = this["film"].entityId() ?: return null
        val tmdbId = this["tmdb"]?.value?.toIntOrNull() ?: return null
        val title = this["title"]?.value ?: return null
        val released = this["released"]?.value?.toIntOrNull()
        return Winner(
            entry =
                CuratedListEntry(
                    title = title,
                    year = released,
                    imdbId =
                        this["imdb"]
                            ?.value
                            ?.takeIf { it.startsWith("tt") }
                            ?.let(CuratedListParser::normalizeImdbId),
                    tmdbId = tmdbId,
                ),
            awardYear = awardYears[film] ?: released ?: 0,
        )
    }

    private fun SparqlValue?.entityId(): String? =
        this?.value?.substringAfterLast('/')?.takeIf { ENTITY_ID.matches(it) }

    private fun winnerQueries(list: WikidataAwardList): List<String> {
        val awards =
            when (list) {
                WikidataAwardList.BEST_PICTURE -> "VALUES ?award { wd:$BEST_PICTURE }"
                WikidataAwardList.OSCARS -> OSCAR_CATEGORIES
            }
        val wins =
            when (list) {
                WikidataAwardList.BEST_PICTURE -> listOf(FILM_WINS)
                WikidataAwardList.OSCARS -> listOf(FILM_WINS, PERSON_WINS)
            }
        return wins.map { win ->
            """
            SELECT ?film (MAX(YEAR(?day)) AS ?year) WHERE {
              $awards
              $win
              ?film wdt:P4947 ?tmdb .
              OPTIONAL { ?win pq:P585 ?day }
            } GROUP BY ?film
            """
                .trimIndent()
        }
    }

    private fun detailQuery(films: List<String>): String =
        """
        SELECT ?film (MIN(?tmdbId) AS ?tmdb) (MIN(?imdbId) AS ?imdb)
          (MIN(YEAR(?release)) AS ?released) (SAMPLE(COALESCE(?en, ?mul)) AS ?title) WHERE {
          VALUES ?film { ${films.joinToString(" ") { "wd:$it" }} }
          ?film wdt:P4947 ?tmdbId .
          OPTIONAL { ?film wdt:P345 ?imdbId }
          OPTIONAL { ?film wdt:P577 ?release }
          OPTIONAL { ?film rdfs:label ?en . FILTER(LANG(?en) = "en") }
          OPTIONAL { ?film rdfs:label ?mul . FILTER(LANG(?mul) = "mul") }
        } GROUP BY ?film
        """
            .trimIndent()

    private class Winner(val entry: CuratedListEntry, val awardYear: Int)

    private companion object {
        const val DETAIL_BATCH = 400
        const val ATTEMPTS = 2
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val BEST_PICTURE = "Q102427"
        const val ACADEMY_AWARDS = "Q19020"
        const val ACADEMY = "Q212329"
        const val OSCAR_NOMINATION = "Q125495049"
        const val OSCARS_FAN_FAVORITE = "Q111210907"
        const val GOYA_CEREMONY = "Q2463712"
        const val OSCAR_CATEGORIES =
            "{ ?award wdt:P31 wd:$ACADEMY_AWARDS } UNION { ?award wdt:P361 wd:$ACADEMY_AWARDS } " +
                "UNION { ?award wdt:P279 wd:$ACADEMY_AWARDS } " +
                "UNION { ?award wdt:P1027 wd:$ACADEMY } " +
                "FILTER(?award NOT IN " +
                "(wd:$OSCAR_NOMINATION, wd:$OSCARS_FAN_FAVORITE, wd:$GOYA_CEREMONY))"
        const val FILM_WINS = "?film p:P166 ?win . ?win ps:P166 ?award ."
        const val PERSON_WINS = "?winner p:P166 ?win . ?win ps:P166 ?award ; pq:P1686 ?film ."
        val RETRY_DELAY = 5.seconds
        val ENTITY_ID = Regex("Q\\d+")
    }
}
