package com.nuvio.app.features.tmdb

import com.nuvio.app.features.details.MetaCompany
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaPerson
import com.nuvio.app.features.details.MetaTrailer
import com.nuvio.app.features.details.MetaVideo
import com.nuvio.app.features.details.MetaWatchProvider
import com.nuvio.app.features.details.WatchProviderAccessType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TmdbMetadataServiceTest {
    @Test
    fun `buildStandaloneMeta maps tmdb enrichment without addon meta`() {
        val enrichment = TmdbEnrichment(
            localizedTitle = "TMDB Movie",
            description = "TMDB description",
            genres = listOf("Adventure"),
            backdrop = "backdrop",
            logo = "logo",
            poster = "poster",
            people = listOf(MetaPerson(name = "Cast Member", role = "Hero")),
            director = listOf("Director"),
            writer = listOf("Writer"),
            releaseInfo = "2026-01-01",
            rating = 8.4,
            runtimeMinutes = 105,
            ageRating = "PG-13",
            status = "Released",
            countries = listOf("US", "GB"),
            language = "en",
            productionCompanies = listOf(MetaCompany(name = "Studio")),
            networks = emptyList(),
            watchProviders = listOf(
                MetaWatchProvider(
                    id = 8,
                    name = "Netflix",
                    logo = "https://image.tmdb.org/t/p/w185/netflix.jpg",
                    accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION),
                ),
            ),
            watchProvidersLink = "https://www.themoviedb.org/movie/123/watch",
        )

        val result = TmdbMetadataService.buildStandaloneMeta(
            type = "movie",
            id = "tmdb:123",
            tmdbId = 123,
            enrichment = enrichment,
        )

        assertEquals("tmdb:123", result.id)
        assertEquals("movie", result.type)
        assertEquals("TMDB Movie", result.name)
        assertEquals("TMDB description", result.description)
        assertEquals("8.4", result.imdbRating)
        assertEquals("105m", result.runtime)
        assertEquals("US, GB", result.country)
        assertEquals(listOf("Cast Member"), result.cast.map { it.name })
        assertEquals(listOf("Studio"), result.productionCompanies.map { it.name })
        assertEquals(listOf("Netflix"), result.watchProviders.map { it.name })
        assertEquals("https://www.themoviedb.org/movie/123/watch", result.watchProvidersLink)
    }

    @Test
    fun `applyEnrichment replaces enabled metadata groups`() {
        val base = MetaDetails(
            id = "tt1234567",
            type = "series",
            name = "Original",
            description = "Addon description",
            videos = listOf(
                MetaVideo(
                    id = "ep1",
                    title = "Episode 1",
                    released = "2023-12-31T19:00:00Z",
                    season = 1,
                    episode = 1,
                ),
            ),
        )
        val enrichment = TmdbEnrichment(
            localizedTitle = "Localized",
            description = "TMDB description",
            genres = listOf("Drama", "Mystery"),
            backdrop = "https://example.com/backdrop.jpg",
            logo = "https://example.com/logo.png",
            poster = "https://example.com/poster.jpg",
            people = listOf(MetaPerson(name = "Person", role = "Creator")),
            director = listOf("Director Name"),
            writer = emptyList(),
            releaseInfo = "2024-01-01",
            rating = 8.4,
            runtimeMinutes = 52,
            ageRating = "TV-MA",
            status = "Returning Series",
            countries = listOf("US"),
            language = "en",
            productionCompanies = listOf(MetaCompany(name = "A24")),
            networks = listOf(MetaCompany(name = "HBO")),
        )
        val episodes = mapOf(
            (1 to 1) to TmdbEpisodeEnrichment(
                title = "Pilot",
                overview = "Episode overview",
                thumbnail = "https://example.com/thumb.jpg",
                airDate = "2024-01-01",
                runtimeMinutes = 58,
            ),
        )

        val result = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = enrichment,
            episodeMap = episodes,
            settings = TmdbSettings(enabled = true),
        )

        assertEquals("Localized", result.name)
        assertEquals("TMDB description", result.description)
        assertEquals(listOf("Drama", "Mystery"), result.genres)
        assertEquals("8.4", result.imdbRating)
        assertEquals("TV-MA", result.ageRating)
        assertEquals("52m", result.runtime)
        assertEquals(listOf("Director Name"), result.director)
        assertEquals(listOf("A24"), result.productionCompanies.map { it.name })
        assertEquals(listOf("HBO"), result.networks.map { it.name })
        assertEquals("Pilot", result.videos.first().title)
        assertEquals(58, result.videos.first().runtime)
        assertEquals("2023-12-31T19:00:00Z", result.videos.first().released)
    }

    @Test
    fun `applyEnrichment does not replace episode release dates from TMDB`() {
        val addonRelease = "2023-12-31T19:00:00Z"
        val base = MetaDetails(
            id = "tt1234567",
            type = "series",
            name = "Original",
            videos = listOf(
                MetaVideo(
                    id = "ep1",
                    title = "Episode 1",
                    released = addonRelease,
                    season = 1,
                    episode = 1,
                ),
            ),
        )
        val episodes = mapOf(
            (1 to 1) to TmdbEpisodeEnrichment(
                title = null,
                overview = null,
                thumbnail = null,
                airDate = "2024-01-01",
                runtimeMinutes = null,
            ),
        )

        val result = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = null,
            episodeMap = episodes,
            settings = TmdbSettings(enabled = true),
        )

        assertEquals(addonRelease, result.videos.first().released)
    }

    @Test
    fun `applyEnrichment does not replace top level release dates from TMDB`() {
        val base = MetaDetails(
            id = "tt1234567",
            type = "series",
            name = "Original",
            releaseInfo = "2023-12-31T19:00:00Z",
            lastAirDate = "2023-12-31T20:00:00Z",
        )
        val enrichment = TmdbEnrichment(
            localizedTitle = null,
            description = null,
            genres = emptyList(),
            backdrop = null,
            logo = null,
            poster = null,
            people = emptyList(),
            director = emptyList(),
            writer = emptyList(),
            releaseInfo = "2024-01-01",
            lastAirDate = "2024-12-31",
            rating = null,
            runtimeMinutes = null,
            ageRating = null,
            status = null,
            countries = emptyList(),
            language = null,
            productionCompanies = emptyList(),
            networks = emptyList(),
        )

        val result = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = enrichment,
            episodeMap = emptyMap(),
            settings = TmdbSettings(enabled = true),
        )

        assertEquals(base.releaseInfo, result.releaseInfo)
        assertEquals(base.lastAirDate, result.lastAirDate)
    }

    @Test
    fun `applyEnrichment merges addon trailers with TMDB trailers`() {
        val addonYouTube = MetaTrailer(id = "yt", key = "aaaaaaaaaaa", name = "Addon", site = "YouTube")
        val addonDirect = MetaTrailer(
            id = "https://cdn.example/trailer.mp4",
            key = "https://cdn.example/trailer.mp4",
            name = "Direct",
            site = "Direct",
            url = "https://cdn.example/trailer.mp4",
        )
        val tmdbTrailer = MetaTrailer(id = "tmdb", key = "bbbbbbbbbbb", name = "TMDB", site = "YouTube", fromTmdb = true)
        val tmdbDuplicate = MetaTrailer(id = "tmdb-dup", key = "aaaaaaaaaaa", name = "TMDB copy", site = "YouTube", fromTmdb = true)
        val base = MetaDetails(
            id = "tt1234567",
            type = "movie",
            name = "Movie",
            trailers = listOf(addonYouTube, addonDirect),
        )

        val result = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = TmdbEnrichment(
                localizedTitle = null,
                description = null,
                genres = emptyList(),
                backdrop = null,
                logo = null,
                poster = null,
                people = emptyList(),
                director = emptyList(),
                writer = emptyList(),
                releaseInfo = null,
                rating = null,
                runtimeMinutes = null,
                ageRating = null,
                status = null,
                countries = emptyList(),
                language = null,
                productionCompanies = emptyList(),
                networks = emptyList(),
                trailers = listOf(tmdbTrailer, tmdbDuplicate),
            ),
            episodeMap = emptyMap(),
            settings = TmdbSettings(enabled = true),
        )

        assertEquals(listOf("tmdb", "tmdb-dup", "https://cdn.example/trailer.mp4"), result.trailers.map { it.id })
    }

    @Test
    fun `applyEnrichment preserves disabled groups`() {
        val base = MetaDetails(
            id = "tt7654321",
            type = "movie",
            name = "Original",
            description = "Original description",
            videos = listOf(
                MetaVideo(
                    id = "movie",
                    title = "Original title",
                ),
            ),
        )
        val enrichment = TmdbEnrichment(
            localizedTitle = "Localized",
            description = "TMDB description",
            genres = listOf("Sci-Fi"),
            backdrop = "backdrop",
            logo = "logo",
            poster = "poster",
            people = listOf(MetaPerson(name = "Cast Member")),
            director = listOf("Director"),
            writer = listOf("Writer"),
            releaseInfo = "2025-05-05",
            rating = 7.2,
            runtimeMinutes = 124,
            ageRating = "PG-13",
            status = "Released",
            countries = listOf("US"),
            language = "en",
            productionCompanies = listOf(MetaCompany(name = "Studio")),
            networks = emptyList(),
        )

        val result = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = enrichment,
            episodeMap = emptyMap(),
            settings = TmdbSettings(
                enabled = true,
                useArtwork = false,
                useBasicInfo = false,
                useDetails = false,
                useCredits = false,
                useProductions = false,
                useNetworks = false,
                useEpisodes = false,
            ),
        )

        assertEquals(base.name, result.name)
        assertEquals(base.description, result.description)
        assertEquals(base.genres, result.genres)
        assertEquals(base.director, result.director)
        assertEquals(base.cast, result.cast)
        assertEquals(base.productionCompanies, result.productionCompanies)
    }

    @Test
    fun `containsCjkOrHangul detects Japanese Chinese and Korean scripts`() {
        assertTrue(containsCjkOrHangul("田中敦子"))
        assertTrue(containsCjkOrHangul("成龙"))
        assertTrue(containsCjkOrHangul("김수현"))
        assertFalse(containsCjkOrHangul("Atsuko Tanaka"))
        assertFalse(containsCjkOrHangul("Scarlett Johansson"))
    }

    @Test
    fun `isTalkShowGuestAppearance skips talk show guests but keeps hosts and other series`() {
        assertTrue(isTalkShowGuestAppearance(listOf(10767, 35), "Self - Guest"))
        assertTrue(isTalkShowGuestAppearance(listOf(10767), "Self"))
        assertTrue(isTalkShowGuestAppearance(listOf(10767), null))
        assertFalse(isTalkShowGuestAppearance(listOf(10767), "Self - Host"))
        assertFalse(isTalkShowGuestAppearance(listOf(10767), "Co-Host"))
        assertFalse(isTalkShowGuestAppearance(listOf(18, 80), "Self"))
        assertFalse(isTalkShowGuestAppearance(emptyList(), "Detective Ghost"))
        assertTrue(isTalkShowGuestAppearance(listOf(10767), "Ghost"))
    }

    @Test
    fun `resolvePersonName falls back Japanese names to Romaji for non-Japanese locales`() {
        assertEquals(
            "Atsuko Tanaka",
            resolvePersonName("田中敦子", "Atsuko Tanaka", null, "tr-TR"),
        )
        assertEquals(
            "Atsuko Tanaka",
            resolvePersonName("田中敦子", "田中敦子", "Atsuko Tanaka", "de-DE"),
        )
    }

    @Test
    fun `resolvePersonName keeps Japanese names when user language is Japanese`() {
        assertEquals(
            "田中敦子",
            resolvePersonName("田中敦子", "Atsuko Tanaka", "Atsuko Tanaka", "ja-JP"),
        )
    }

    @Test
    fun `resolvePersonName falls back Hangul names to Latin for non-Korean locales`() {
        assertEquals(
            "Kim Soo-hyun",
            resolvePersonName("김수현", "Kim Soo-hyun", null, "de-DE"),
        )
        assertEquals(
            "Kim Soo-hyun",
            resolvePersonName("김수현", "김수현", "Kim Soo-hyun", "fr-FR"),
        )
    }

    @Test
    fun `resolvePersonName keeps Hangul when user language is Korean`() {
        assertEquals(
            "김수현",
            resolvePersonName("김수현", "Kim Soo-hyun", "Kim Soo-hyun", "ko-KR"),
        )
    }

    @Test
    fun `resolvePersonName falls back Chinese hanzi to stage name for non-Chinese locales`() {
        assertEquals(
            "Jackie Chan",
            resolvePersonName("成龙", "Jackie Chan", null, "es-ES"),
        )
        assertEquals(
            "Jackie Chan",
            resolvePersonName("成龙", "成龙", "Jackie Chan", "en-US"),
        )
    }

    @Test
    fun `resolvePersonName keeps hanzi when user language is Chinese`() {
        assertEquals(
            "成龙",
            resolvePersonName("成龙", "Jackie Chan", "Jackie Chan", "zh-CN"),
        )
    }

    @Test
    fun `resolvePersonName leaves already-Latin names unchanged`() {
        assertEquals(
            "Scarlett Johansson",
            resolvePersonName("Scarlett Johansson", "Scarlett Johansson", null, "tr-TR"),
        )
        assertEquals(
            "Tom Hanks",
            resolvePersonName("Tom Hanks", "Tom Hanks", null, "ja-JP"),
        )
    }

    @Test
    fun `resolvePersonName handles null and blank inputs`() {
        assertEquals("Takuya Kimura", resolvePersonName(null, "Takuya Kimura", null, "tr-TR"))
        assertEquals("Scarlett Johansson", resolvePersonName("Scarlett Johansson", null, null, "tr-TR"))
        assertNull(resolvePersonName(null, null, null, "tr-TR"))
        assertEquals(
            "Takuya Kimura",
            resolvePersonName("  木村拓哉  ", "Takuya Kimura", null, "fr-FR"),
        )
    }

    @Test
    fun `resolvePersonName falls back CJK filmography titles to English`() {
        assertEquals(
            "Ghost in the Shell: Stand Alone Complex",
            resolvePersonName(
                "攻殻機動隊 STAND ALONE COMPLEX",
                "攻殻機動隊 STAND ALONE COMPLEX",
                "Ghost in the Shell: Stand Alone Complex",
                "pl-PL",
            ),
        )
        assertEquals(
            "Make My Day",
            resolvePersonName("Make My Day", "Make My Day", null, "pl-PL"),
        )
    }

    @Test
    fun `resolvePersonName keeps CJK filmography titles for Japanese locale`() {
        assertEquals(
            "攻殻機動隊 STAND ALONE COMPLEX",
            resolvePersonName(
                "攻殻機動隊 STAND ALONE COMPLEX",
                "攻殻機動隊 STAND ALONE COMPLEX",
                "Ghost in the Shell: Stand Alone Complex",
                "ja-JP",
            ),
        )
    }

    @Test
    fun `network browse falls back CJK titles to English`() {
        val localizedResults = listOf(
            TmdbDiscoverResult(
                id = 57775,
                name = "ちびまる子ちゃん",
                originalName = "ちびまる子ちゃん",
                posterPath = "/maruko.jpg",
                firstAirDate = "1990-01-07",
            ),
            TmdbDiscoverResult(
                id = 37854,
                name = "One Piece",
                originalName = "ワンピース",
                posterPath = "/op.jpg",
                firstAirDate = "1999-10-20",
            ),
        )
        val englishResults = listOf(
            TmdbDiscoverResult(
                id = 57775,
                name = "Chibi Maruko-chan",
                originalName = "ちびまる子ちゃん",
                posterPath = "/maruko.jpg",
            ),
        )

        assertTrue(discoverResultsContainCjkTitles(localizedResults))
        val englishTitlesById = englishDiscoverTitlesById(englishResults)

        val titles = localizedResults.associate { result ->
            result.id to resolvePersonName(
                localizedName = result.title ?: result.name,
                originalName = result.originalTitle ?: result.originalName,
                fallbackEnglishName = englishTitlesById[result.id],
                preferredLanguage = "tr-TR",
            )
        }

        assertEquals("Chibi Maruko-chan", titles[57775])
        assertEquals("One Piece", titles[37854])
    }

    @Test
    fun `buildWatchProviders merges offer types per provider`() {
        val region = TmdbWatchProviderRegion(
            link = "https://www.themoviedb.org/movie/123/watch",
            flatrate = listOf(
                TmdbWatchProviderEntry(
                    providerId = 8,
                    providerName = "Netflix",
                    logoPath = "/netflix.jpg",
                    displayPriority = 1,
                ),
                TmdbWatchProviderEntry(
                    providerId = 1899,
                    providerName = "Max",
                    logoPath = "/max.jpg",
                    displayPriority = 2,
                ),
            ),
            rent = listOf(
                TmdbWatchProviderEntry(
                    providerId = 8,
                    providerName = "Netflix",
                    logoPath = "/netflix.jpg",
                    displayPriority = 1,
                ),
                TmdbWatchProviderEntry(
                    providerId = 2,
                    providerName = "Apple TV",
                    logoPath = "/apple.jpg",
                    displayPriority = 3,
                ),
            ),
        )

        val providers = buildWatchProviders(region)

        assertEquals(listOf("Netflix", "Max", "Apple TV"), providers.map { it.name })
        assertEquals(
            listOf(WatchProviderAccessType.SUBSCRIPTION, WatchProviderAccessType.RENT),
            providers.first().accessTypes,
        )
        assertEquals(listOf(WatchProviderAccessType.SUBSCRIPTION), providers[1].accessTypes)
        assertEquals("https://image.tmdb.org/t/p/w185/netflix.jpg", providers.first().logo)
    }

    @Test
    fun `buildWatchProviders skips blank names and keeps direct access first`() {
        val region = TmdbWatchProviderRegion(
            free = listOf(
                TmdbWatchProviderEntry(providerId = 1, providerName = "   ", logoPath = "/blank.jpg"),
                TmdbWatchProviderEntry(
                    providerId = 2,
                    providerName = "Pluto TV",
                    logoPath = "/pluto.jpg",
                    displayPriority = 5,
                ),
            ),
            ads = listOf(
                TmdbWatchProviderEntry(
                    providerId = 2,
                    providerName = "Pluto TV",
                    logoPath = "/pluto.jpg",
                    displayPriority = 5,
                ),
            ),
        )

        val providers = buildWatchProviders(region)

        assertEquals(listOf("Pluto TV"), providers.map { it.name })
        assertEquals(
            listOf(WatchProviderAccessType.FREE, WatchProviderAccessType.ADS),
            providers.single().accessTypes,
        )
    }

    @Test
    fun `mergeProviderCatalogs dedupes by id keeping movie entries first`() {
        val movie = listOf(
            MetaWatchProvider(id = 8, name = "Netflix"),
            MetaWatchProvider(id = 119, name = "Amazon Prime Video"),
        )
        val tv = listOf(
            MetaWatchProvider(id = 119, name = "Amazon Prime Video TV"),
            MetaWatchProvider(id = 300, name = "TV Only Service"),
        )

        val merged = mergeProviderCatalogs(movie, tv)

        assertEquals(listOf(8, 119, 300), merged.map { it.id })
        assertEquals("Amazon Prime Video", merged[1].name)
    }

    @Test
    fun `watch provider region follows the tmdb language`() {
        assertEquals("BR", preferredWatchProviderRegion("pt-BR"))
        assertEquals("US", preferredWatchProviderRegion("en"))
        assertEquals("PT", preferredWatchProviderRegion("pt"))
        assertEquals("JP", preferredWatchProviderRegion("ja-JP"))
    }

    @Test
    fun `applyEnrichment honors the watch providers module`() {
        val enrichment = TmdbEnrichment(
            localizedTitle = "Title",
            description = null,
            genres = emptyList(),
            backdrop = null,
            logo = null,
            poster = null,
            people = emptyList(),
            director = emptyList(),
            writer = emptyList(),
            releaseInfo = null,
            rating = null,
            runtimeMinutes = null,
            ageRating = null,
            status = null,
            countries = emptyList(),
            language = null,
            productionCompanies = emptyList(),
            networks = emptyList(),
            watchProviders = listOf(
                MetaWatchProvider(
                    id = 8,
                    name = "Netflix",
                    accessTypes = listOf(WatchProviderAccessType.SUBSCRIPTION),
                ),
            ),
            watchProvidersLink = "https://www.themoviedb.org/movie/1/watch",
        )
        val base = MetaDetails(id = "1", type = "movie", name = "Title")

        val enabled = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = enrichment,
            episodeMap = emptyMap(),
            settings = TmdbSettings(enabled = true),
        )
        val disabled = TmdbMetadataService.applyEnrichment(
            meta = base,
            enrichment = enrichment,
            episodeMap = emptyMap(),
            settings = TmdbSettings(enabled = true, useWatchProviders = false),
        )

        assertEquals(listOf("Netflix"), enabled.watchProviders.map { it.name })
        assertEquals("https://www.themoviedb.org/movie/1/watch", enabled.watchProvidersLink)
        assertTrue(disabled.watchProviders.isEmpty())
        assertNull(disabled.watchProvidersLink)
    }
}
