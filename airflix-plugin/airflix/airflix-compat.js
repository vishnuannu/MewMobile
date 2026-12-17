/*
 * AirFlix -> MewMobile compatibility adapter.
 *
 * MewMobile calls:
 *   getStreams(tmdbId, mediaType, season, episode)
 *
 * The upstream AirFlix/Vega provider runtime is not API-compatible with
 * MewMobile's getStreams contract. Its third-party host extraction and
 * access-control bypass routines are intentionally not imported here.
 *
 * This adapter is deliberately fail-closed: it returns no playback entries
 * until an authorized direct-source API/provider is configured and verified.
 */
module.exports.getStreams = async function (tmdbId, mediaType, season, episode) {
  console.info(
    "[AirFlix] Compatibility adapter loaded",
    "tmdbId=" + String(tmdbId || ""),
    "type=" + String(mediaType || ""),
    "season=" + String(season || ""),
    "episode=" + String(episode || "")
  );

  console.warn(
    "[AirFlix] No authorized direct playback endpoint is configured; returning no streams."
  );

  return [];
};
