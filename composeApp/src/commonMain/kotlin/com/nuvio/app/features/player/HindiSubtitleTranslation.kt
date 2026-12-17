package com.nuvio.app.features.player

import com.nuvio.app.core.network.createApiHttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Free, keyless translation adapter using MyMemory's public translation endpoint.
 *
 * The provider has anonymous daily limits and is an online service. Callers should
 * make the user initiate translation and surface quota/network errors without
 * interrupting playback. Subtitle timestamps are never sent to the service.
 */
internal object HindiSubtitleTranslation {
    private const val ENDPOINT = "https://api.mymemory.translated.net/get"
    private const val MAX_CUE_CHARS = 450
    private val client by lazy { createApiHttpClient() }
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun translateSrtToHindi(contents: String): String {
        val cues = parseSrtCues(contents)
        require(cues.isNotEmpty()) { "No supported SRT subtitle cues were found." }

        if (cues.all { detectSubtitleScript(it.text) == SubtitleScript.DEVANAGARI }) {
            return contents
        }

        val translated = cues.map { cue ->
            when (detectSubtitleScript(cue.text)) {
                SubtitleScript.DEVANAGARI -> cue.text
                else -> translateCue(cue.text)
            }
        }
        return renderTranslatedSrt(cues, translated)
    }

    private suspend fun translateCue(text: String): String {
        require(text.length <= MAX_CUE_CHARS) {
            "A subtitle line is too long to translate safely (${text.length} characters)."
        }
        val responseText = client.get {
            url(ENDPOINT)
            parameter("q", text)
            parameter("langpair", "auto|hi")
        }.bodyAsText()

        val root = json.parseToJsonElement(responseText).jsonObject
        val status = root["responseStatus"]?.jsonPrimitive?.content?.toIntOrNull()
        require(status == 200) {
            root["responseDetails"]?.jsonPrimitive?.content
                ?: "Translation service returned an unsuccessful response."
        }
        val translated = root["responseData"]?.jsonObject
            ?.get("translatedText")?.jsonPrimitive?.content
            ?.decodeBasicHtmlEntities()
            ?.trim()
        require(!translated.isNullOrBlank()) { "Translation service returned empty Hindi text." }
        return translated
    }

    private fun String.decodeBasicHtmlEntities(): String =
        replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
}
