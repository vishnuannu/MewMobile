package com.nuvio.app.features.player

/**
 * Lightweight script detection for subtitle text.
 *
 * This deliberately identifies scripts, not natural languages: Latin text is not
 * necessarily English and Devanagari text is not necessarily Hindi. The result is
 * used only to decide whether a Hindi translation is likely to be needed.
 */
internal enum class SubtitleScript {
    DEVANAGARI,
    LATIN,
    OTHER,
    MIXED,
}

internal fun detectSubtitleScript(text: String): SubtitleScript {
    var devanagari = 0
    var latin = 0
    var otherLetters = 0

    text.forEach { character ->
        when (character.code) {
            in 0x0900..0x097F -> devanagari++
            in 0x0041..0x005A, in 0x0061..0x007A,
            in 0x00C0..0x024F -> latin++
            else -> if (character.isLetter()) otherLetters++
        }
    }

    val recognized = devanagari + latin + otherLetters
    if (recognized == 0) return SubtitleScript.OTHER
    if (devanagari > 0 && (latin > 0 || otherLetters > 0)) return SubtitleScript.MIXED
    if (devanagari > 0) return SubtitleScript.DEVANAGARI
    if (latin > 0 && otherLetters == 0) return SubtitleScript.LATIN
    return SubtitleScript.OTHER
}

/**
 * Splits an SRT document into cue blocks without changing cue numbering,
 * timestamps, or formatting tags. Translation code can replace only cue text.
 */
internal data class SrtCue(
    val prefix: String,
    val text: String,
)

internal fun parseSrtCues(contents: String): List<SrtCue> {
    val normalized = contents.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    return normalized.trim().split(Regex("\n[ \t]*\n+"))
        .mapNotNull { rawBlock ->
            val lines = rawBlock.split('\n')
            val timingIndex = lines.indexOfFirst { line ->
                line.contains("-->") &&
                    Regex("""\d{2}:\d{2}:\d{2}[,.]\d{3}""").containsMatchIn(line)
            }
            if (timingIndex < 0 || timingIndex == lines.lastIndex) return@mapNotNull null

            SrtCue(
                prefix = lines.take(timingIndex + 1).joinToString("\n"),
                text = lines.drop(timingIndex + 1).joinToString("\n"),
            )
        }
}

internal fun renderTranslatedSrt(cues: List<SrtCue>, translatedText: List<String>): String {
    require(cues.size == translatedText.size) {
        "Translated subtitle cue count must match the original cue count."
    }
    return cues.mapIndexed { index, cue ->
        cue.prefix + "\n" + translatedText[index]
    }.joinToString("\n\n")
}
