package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParentalGuideRepositoryTest {

    @Test
    fun `dominant severity ignores none when none has more votes`() {
        val category = ImdbApiParentsGuideCategory(
            category = "VIOLENCE",
            severityBreakdowns = listOf(
                ImdbApiSeverityBreakdown("none", 12),
                ImdbApiSeverityBreakdown("mild", 7),
                ImdbApiSeverityBreakdown("moderate", 3),
            ),
        )

        assertNull(resolveParentalGuideSeverity(category))
    }

    @Test
    fun `dominant severity chooses highest voted non-none severity`() {
        val category = ImdbApiParentsGuideCategory(
            category = "VIOLENCE",
            severityBreakdowns = listOf(
                ImdbApiSeverityBreakdown("none", 2),
                ImdbApiSeverityBreakdown("mild", 5),
                ImdbApiSeverityBreakdown("severe", 9),
            ),
        )

        assertEquals("severe", resolveParentalGuideSeverity(category))
    }

    @Test
    fun `warnings are sorted by severity and localized`() {
        val warnings = buildParentalWarnings(
            guide = ParentalGuideResult(
                nudity = "mild",
                violence = "severe",
                profanity = "moderate",
            ),
            labels = ParentalGuideLabels(
                nudity = "Nudity",
                violence = "Violence",
                profanity = "Profanity",
                alcohol = "Alcohol/Drugs",
                frightening = "Frightening",
                severe = "Severe",
                moderate = "Moderate",
                mild = "Mild",
            ),
        )

        assertEquals(listOf("Violence", "Profanity", "Nudity"), warnings.map { it.label })
        assertEquals(listOf("Severe", "Moderate", "Mild"), warnings.map { it.severity })
    }

    @Test
    fun `ids are extracted from common player id shapes`() {
        assertEquals("tt15398776", extractParentalGuideImdbId("tt15398776:1:2"))
        assertEquals("tt15398776", extractParentalGuideImdbId("series:tt15398776:1:2"))
        assertEquals(12345, extractParentalGuideTmdbId("tmdb:12345"))
        assertEquals(12345, extractParentalGuideTmdbId("series:tmdb:12345"))
    }

    @Test
    fun `api categories map to ordered per-level severity votes`() {
        val details = mapParentalGuideCategoriesToDetails(
            listOf(
                ImdbApiParentsGuideCategory(
                    category = "SEXUAL_CONTENT",
                    severityBreakdowns = listOf(
                        ImdbApiSeverityBreakdown("severe", 1121),
                        ImdbApiSeverityBreakdown("moderate", 909),
                        ImdbApiSeverityBreakdown("unknown-level", 7),
                        ImdbApiSeverityBreakdown("none", 85),
                        ImdbApiSeverityBreakdown("mild", 208),
                    ),
                    reviews = listOf(
                        ImdbApiParentsGuideReview(text = "  Mild nudity.  ", isSpoiler = false),
                        ImdbApiParentsGuideReview(text = "   ", isSpoiler = true),
                    ),
                ),
            ),
        )

        val nudity = details.categories.single()
        assertEquals(ParentalGuideCategoryKey.NUDITY, nudity.key)
        assertEquals(2323, nudity.totalVotes)
        assertEquals(
            listOf("none" to 85, "mild" to 208, "moderate" to 909, "severe" to 1121),
            nudity.severityVotes.map { it.level to it.votes },
        )
        assertEquals(listOf("Mild nudity."), nudity.reviews.map { it.text })
    }

    @Test
    fun `translation target language is derived from the app language`() {
        assertEquals("pt", translationTargetLanguage("pt-BR"))
        assertEquals("de", translationTargetLanguage("de-AT"))
        assertEquals("zh-CN", translationTargetLanguage("zh-TW"))
        assertNull(translationTargetLanguage("en-US"))
        assertNull(translationTargetLanguage(""))
    }

    @Test
    fun `query component encoding keeps unreserved characters and escapes the rest`() {
        assertEquals("a%20b%26c%C3%A9", encodeQueryComponent("a b&cé"))
        assertEquals("plain-text_1.2~x", encodeQueryComponent("plain-text_1.2~x"))
    }

    @Test
    fun `translation batches stay within the encoded query budget in order`() {
        val texts = List(6) { "description $it" }

        val batches = buildTranslationBatches(texts, maxEncodedChars = 40)

        assertEquals(listOf(0, 1, 2, 3, 4, 5), batches.flatten())
        assertTrue(batches.size > 1, "expected more than one batch")
        batches.forEach { batch ->
            val encoded = batch.joinToString("\n") { texts[it] }.let(::encodeQueryComponent)
            assertTrue(
                encoded.length <= 40 || batch.size == 1,
                "batch of size ${batch.size} exceeded the budget",
            )
        }
    }

    @Test
    fun `google translate response concatenates its translated segments`() {
        val body = """[[["Olá mundo","Hello world",null,null,10]],null,"pt"]"""

        assertEquals("Olá mundo", parseGoogleTranslateResponse(body))
        assertNull(parseGoogleTranslateResponse("not-json"))
        assertNull(parseGoogleTranslateResponse("""[null,null,"pt"]"""))
    }

    @Test
    fun `translation is applied per line with empty lines falling back to the original`() {
        assertEquals(
            listOf("Uma luta termina com sangue.", "The killer is early."),
            applyGoogleTranslation(
                listOf("A fight ends with visible blood.", "The killer is early."),
                "Uma luta termina com sangue.\n  ",
            ),
        )
        assertNull(
            applyGoogleTranslation(
                listOf("one", "two"),
                "only one line because the service merged them",
            ),
        )
    }

    @Test
    fun `guide text cleaning strips tags and decodes entities`() {
        assertEquals("It's a test & more", cleanImdbGuideText("It&#39;s a <i>test</i> &amp; more"))
        assertEquals("A & B", cleanImdbGuideText(" A&nbsp;&amp;&nbsp;B "))
    }
}
