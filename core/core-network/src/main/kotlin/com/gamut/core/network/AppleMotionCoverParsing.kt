package com.gamut.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

internal data class AmpToken(
    val value: String,
    val expiresAtEpochSeconds: Long,
)

private val JWT = Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+")

internal fun findAmpToken(
    text: String,
    nowEpochSeconds: Long,
    rejected: String?,
    json: Json,
    decodeBase64Url: (String) -> String,
): AmpToken? =
    JWT.findAll(text).firstNotNullOfOrNull { match ->
        runCatching {
            val value = match.value
            if (value == rejected) return@runCatching null
            val payload = json.parseToJsonElement(decodeBase64Url(value.split('.')[1])).jsonObject
            if (payload["iss"]?.jsonPrimitive?.contentOrNull != "AMPWebPlay") return@runCatching null
            val exp = payload["exp"]?.jsonPrimitive?.longOrNull ?: return@runCatching null
            if (exp <= nowEpochSeconds + TOKEN_MARGIN_SECONDS) return@runCatching null
            AmpToken(value, exp)
        }.getOrNull()
    }

private const val TOKEN_MARGIN_SECONDS = 300L

private val VideoKeyOrder =
    listOf("motionDetailSquare", "motionSquareVideo1x1", "motionDetailTall", "motionTallVideo3x4")

internal fun pickMotionUrl(editorialVideo: JsonObject?): String? {
    if (editorialVideo == null) return null

    fun JsonElement.url(): String? =
        (this as? JsonObject)?.let { o ->
            listOf("video", "videoUrl", "hlsUrl", "url").firstNotNullOfOrNull { o[it]?.jsonPrimitive?.contentOrNull }
        }?.takeIf { it.startsWith("https://") }

    VideoKeyOrder.firstNotNullOfOrNull { editorialVideo[it]?.url() }?.let { return it }
    return editorialVideo.entries
        .firstOrNull { (key, _) -> key.contains("square", ignoreCase = true) }
        ?.value
        ?.url()
}

internal data class AmpAlbum(
    val id: String,
    val name: String,
    val artist: String,
    val motionUrl: String?,
)

internal fun parseAlbums(root: JsonElement?): List<AmpAlbum> {
    val data = (root as? JsonObject)?.get("data") as? JsonArray ?: return emptyList()
    return data.mapNotNull { it.toAlbum() }
}

internal fun parseSearchAlbums(root: JsonElement?): List<AmpAlbum> {
    val data =
        ((root as? JsonObject)?.get("results") as? JsonObject)
            ?.get("albums")
            ?.let { it as? JsonObject }
            ?.get("data") as? JsonArray ?: return emptyList()
    return data.mapNotNull { it.toAlbum() }
}

internal data class AmpSong(
    val title: String,
    val artist: String,
    val albumId: String?,
)

internal fun parseSearchSongs(root: JsonElement?): List<AmpSong> {
    val data =
        ((root as? JsonObject)?.get("results") as? JsonObject)
            ?.get("songs")
            ?.let { it as? JsonObject }
            ?.get("data") as? JsonArray ?: return emptyList()
    return data.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val attrs = o["attributes"] as? JsonObject ?: return@mapNotNull null
        val albumId =
            ((o["relationships"] as? JsonObject)?.get("albums") as? JsonObject)
                ?.get("data")
                ?.let { it as? JsonArray }
                ?.firstOrNull()
                ?.let { it as? JsonObject }
                ?.get("id")
                ?.jsonPrimitive
                ?.contentOrNull
        AmpSong(
            title = attrs["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            artist = attrs["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            albumId = albumId,
        )
    }
}

private fun JsonElement.toAlbum(): AmpAlbum? {
    val o = this as? JsonObject ?: return null
    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return null
    val attrs = o["attributes"] as? JsonObject ?: return null
    return AmpAlbum(
        id = id,
        name = attrs["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        artist = attrs["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        motionUrl = pickMotionUrl(attrs["editorialVideo"] as? JsonObject),
    )
}
