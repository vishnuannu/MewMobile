package com.nuvio.app.features.player

import kotlin.test.Test
import kotlin.test.assertEquals

class HindiSubtitleTranslationSupportTest {
    @Test
    fun hindiCuesAreNotChangedByScriptDetectionPath() {
        val source = "1\n00:00:01,000 --> 00:00:02,000\nनमस्ते"
        val cues = parseSrtCues(source)
        assertEquals(SubtitleScript.DEVANAGARI, detectSubtitleScript(cues.single().text))
        assertEquals(source, renderTranslatedSrt(cues, listOf(cues.single().text)))
    }

    @Test
    fun translatedCuesKeepOriginalTimingAndOrder() {
        val source = "1\n00:00:01,000 --> 00:00:02,000\nHello\n\n2\n00:00:03,000 --> 00:00:04,000\nBye"
        val cues = parseSrtCues(source)
        val output = renderTranslatedSrt(cues, listOf("नमस्ते", "अलविदा"))
        assertEquals(true, output.contains("00:00:01,000 --> 00:00:02,000"))
        assertEquals(true, output.contains("00:00:03,000 --> 00:00:04,000"))
        assertEquals(true, output.indexOf("नमस्ते") < output.indexOf("अलविदा"))
    }
}
