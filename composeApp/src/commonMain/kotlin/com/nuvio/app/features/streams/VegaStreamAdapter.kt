package com.nuvio.app.features.streams

/**
 * Maps the normalized output of a Vega provider into the same stream completion
 * consumed by StreamsRepository and the player source selector.
 *
 * The Vega runtime is responsible for producing normalized results. This adapter
 * deliberately accepts only direct HTTP(S) media URLs; it does not resolve
 * magnets, torrents, protected pages, or provider-specific challenges.
 */
internal data class VegaStreamResult(
    val url: String,
    val title: String? = null,
    val name: String? = null,
    val quality: String? = null,
    val size: String? = null,
    val language: String? = null,
    val provider: String? = null,
    val headers: Map<String, String>? = null,
    val subtitles: List<VegaSubtitleResult>? = null,
)

internal data class VegaSubtitleResult(
    val url: String,
    val language: String,
    val name: String? = null,
    val headers: Map<String, String>? = null,
)

/**
 * Final handoff for the existing player pipeline:
 * Vega result -> StreamItem -> StreamLoadCompletion.PluginScraper.
 */
internal object VegaStreamAdapter {
    fun toPlayerCompletion(
        results: List<VegaStreamResult>,
        providerName: String,
        providerId: String,
    ): StreamLoadCompletion.PluginScraper {
        val streams = results.mapNotNull { result ->
            val mediaUrl = result.url.trim()
            if (!mediaUrl.startsWith("https://", ignoreCase = true) &&
                !mediaUrl.startsWith("http://", ignoreCase = true)
            ) {
                return@mapNotNull null
            }

            val safeHeaders = result.headers.orEmpty().filter { (key, value) ->
                key.isNotBlank() && value.isNotBlank() &&
                    !key.equals("Range", ignoreCase = true)
            }
            val subtitles = result.subtitles.orEmpty().mapNotNull { subtitle ->
                val subtitleUrl = subtitle.url.trim()
                if (!subtitleUrl.startsWith("https://", ignoreCase = true) &&
                    !subtitleUrl.startsWith("http://", ignoreCase = true)
                ) {
                    null
                } else {
                    StreamSubtitle(
                        url = subtitleUrl,
                        language = subtitle.language,
                        name = subtitle.name,
                        headers = subtitle.headers?.filter { (key, value) ->
                            key.isNotBlank() && value.isNotBlank() &&
                                !key.equals("Range", ignoreCase = true)
                        },
                    )
                }
            }

            val details = listOfNotNull(
                result.quality?.takeIf(String::isNotBlank),
                result.size?.takeIf(String::isNotBlank),
                result.language?.takeIf(String::isNotBlank),
            ).joinToString(" • ").ifBlank { null }

            StreamItem(
                name = result.name?.takeIf(String::isNotBlank)
                    ?: result.title?.takeIf(String::isNotBlank)
                    ?: providerName,
                title = result.title?.takeIf(String::isNotBlank),
                description = details,
                url = mediaUrl,
                sourceName = result.provider?.takeIf(String::isNotBlank) ?: providerName,
                addonName = providerName,
                addonId = "vega:$providerId",
                streamType = "http",
                behaviorHints = if (safeHeaders.isEmpty()) {
                    StreamBehaviorHints()
                } else {
                    StreamBehaviorHints(
                        notWebReady = true,
                        proxyHeaders = StreamProxyHeaders(request = safeHeaders),
                    )
                },
                externalSubtitles = subtitles,
            )
        }

        return StreamLoadCompletion.PluginScraper(
            addonId = "vega:$providerId",
            streams = streams,
            error = null,
        )
    }
}
