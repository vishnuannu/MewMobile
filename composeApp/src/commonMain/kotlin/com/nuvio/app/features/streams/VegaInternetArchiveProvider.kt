package com.nuvio.app.features.streams

import com.nuvio.app.features.addons.httpGetText
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Safe, native first provider for the KosiStream Vega bridge.
 *
 * Searches Internet Archive's openly licensed catalogue and emits direct media URLs.
 * Items without an explicit allowlisted license are rejected; archive presence alone
 * is not treated as proof of permission.
 */
internal object VegaInternetArchiveProvider {
    private const val PROVIDER_ID = "internet-archive"
    private const val PROVIDER_NAME = "Vega · Internet Archive"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun search(
        title: String,
        mediaType: String? = null,
        season: Int? = null,
        episode: Int? = null,
    ): StreamLoadCompletion.PluginScraper {
        val query = title.trim().take(120)
        if (query.isBlank()) return completion(emptyList(), "Empty search title")

        val encoded = query.encodeURLParameter()
        val isSeries = mediaType.equals("series", ignoreCase = true) || mediaType.equals("tv", ignoreCase = true) || (season != null && episode != null)
        val episodeTerm = if (isSeries && season != null && episode != null) " OR title:(%22${("season $season episode $episode").encodeURLParameter()}%22)" else ""
        // Search title/creator and episode wording; licensing is still checked per item.
        val searchUrl =
            "https://archive.org/advancedsearch.php?q=(title:($encoded)+OR+creator:($encoded)$episodeTerm)" +
                "+AND+mediatype:movies&fl[]=identifier&fl[]=title&fl[]=year&fl[]=description&rows=100&page=1&output=json"

        val searchRoot = json.parseToJsonElement(httpGetText(searchUrl)).jsonObject
        val docs = searchRoot["response"]?.jsonObject?.get("docs")?.jsonArray.orEmpty()
        val streams = mutableListOf<VegaStreamResult>()

        for (doc in docs.take(30)) {
            val item = doc.jsonObject
            val identifier = item["identifier"]?.jsonPrimitive?.contentOrNull ?: continue
            val itemTitle = item["title"]?.jsonPrimitive?.contentOrNull ?: query
            val normalizedItemTitle = itemTitle.lowercase()
            val trailerTerms = listOf("trailer", "teaser", "promo", "behind the scenes", "clip", "sneak peek", "fan made")
            if (trailerTerms.any(normalizedItemTitle::contains)) continue
            val metadataText = runCatching {
                httpGetText("https://archive.org/metadata/${identifier.encodeURLParameter()}")
            }.getOrNull() ?: continue
            val metadata = runCatching { json.parseToJsonElement(metadataText).jsonObject }.getOrNull() ?: continue
            val itemMetadata = metadata["metadata"]?.jsonObject ?: continue
            val license = itemMetadata["licenseurl"]?.jsonPrimitive?.contentOrNull
                ?: itemMetadata["license"]?.jsonPrimitive?.contentOrNull
                ?: continue
            if (!isAllowedLicense(license)) continue

            val files = metadata["files"]?.jsonArray.orEmpty()
            val videos = files.mapNotNull { element ->
                val file = element.jsonObject
                val name = file["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val lower = name.lowercase()
                if (lower.contains(".thumbs/") || !VIDEO_EXTENSIONS.any(lower::endsWith)) return@mapNotNull null
                val size = file["size"]?.jsonPrimitive?.contentOrNull
                val height = file["height"]?.jsonPrimitive?.contentOrNull
                Triple(name, size, height)
            }.sortedByDescending { it.third?.toIntOrNull() ?: 0 }

            for ((name, size, height) in videos.take(3)) {
                val mediaUrl = "https://archive.org/download/${identifier.encodeURLParameter()}/" +
                    name.split("/").joinToString("/") { it.encodeURLParameter() }
                streams += VegaStreamResult(
                    url = mediaUrl,
                    title = itemTitle,
                    name = itemTitle,
                    quality = height?.takeIf { it.isNotBlank() }?.let { "${it}p" },
                    size = size?.toLongOrNull()?.let(::formatBytes),
                    language = "Original",
                    provider = PROVIDER_NAME,
                )
            }
        }
        return if (streams.isEmpty()) completion(emptyList(), "No matching full video found for $query") else completion(streams)
    }

    private fun completion(
        results: List<VegaStreamResult>,
        error: String? = null,
    ) = VegaStreamAdapter.toPlayerCompletion(
        results = results,
        providerName = PROVIDER_NAME,
        providerId = PROVIDER_ID,
    ).copy(error = error)

    private fun isAllowedLicense(value: String): Boolean {
        val license = value.lowercase()
        return "publicdomain" in license ||
            "creativecommons.org/publicdomain/zero" in license ||
            "creativecommons.org/licenses/by/" in license ||
            "creativecommons.org/licenses/by-sa/" in license
    }

    private fun formatBytes(bytes: Long): String =
        if (bytes >= 1024L * 1024L * 1024L) "${"%.2f".format(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0))} GB"
        else "${bytes / (1024L * 1024L)} MB"

    private val VIDEO_EXTENSIONS = listOf(".mp4", ".m4v", ".webm", ".ogv", ".mov", ".mpeg", ".mpg")
}
