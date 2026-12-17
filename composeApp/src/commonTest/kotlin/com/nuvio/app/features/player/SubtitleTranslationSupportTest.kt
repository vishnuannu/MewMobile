package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SubtitleTranslationSupportTest {
    @Test
    fun detectsDevanagariAndLatinScripts() {
        assertEquals(SubtitleScript.DEVANAGARI, detectSubtitleScript("नमस्ते दुनिया"))
        assertEquals(SubtitleScript.LATIN, detectSubtitleScript("Hello world"))
        assertEquals(SubtitleScript.MIXED, detectSubtitleScript("Hello दुनिया"))
        assertEquals(SubtitleScript.OTHER, detectSubtitleScript("123 --> 456"))
    }

    @Test
    fun parsesAndRendersSrtWithoutChangingCueTiming() {
        val source = "1\n00:00:01,000 --> 00:00:02,500\nHello\n\n2\n00:00:03,000 --> 00:00:04,000\nGoodbye"
        val cues = parseSrtCues(source)

        assertEquals(2, cues.size)
        assertEquals("Hello", cues[0].text)
        val translated = renderTranslatedSrt(cues, listOf("नमस्ते", "अलविदा"))

        assertEquals(
            "1\n00:00:01,000 --> 00:00:02,500\nनमस्ते\n\n2\n00:00:03,000 --> 00:00:04,000\nअलविदा",
            translated,
        )
    }

    @Test
    fun rejectsMismatchedTranslationCueCount() {
        val cues = parseSrtCues("1\n00:00:01,000 --> 00:00:02,000\nHello")
        assertFailsWith<IllegalArgumentException> {
            renderTranslatedSrt(cues, emptyList())
        }
    }
}
