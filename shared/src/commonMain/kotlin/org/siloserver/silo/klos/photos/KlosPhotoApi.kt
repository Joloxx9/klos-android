package org.siloserver.silo.klos.photos

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.siloserver.silo.network.TokenManager
import org.siloserver.silo.network.authScope
import org.siloserver.silo.network.requireSiloAuth
import org.siloserver.silo.network.resolveArtworkUrl

/** Kłos photo libraries: `photo`/`photos` library types, served by `/api/v2/photos/...`. */
fun isPhotoLibraryType(type: String?): Boolean =
    type?.trim()?.lowercase() in setOf("photo", "photos")

enum class KlosPhotoKind { Photo, Video, Live, Motion }

/** Timeline filter; [wire] is the server's `kind` query value. */
enum class KlosPhotoFilter(val wire: String?) { All(null), Photos("photo"), Videos("video"), Motion("motion") }

@Serializable
data class KlosPhotoAsset(
    val id: String,
    @SerialName("library_id") val libraryId: String = "",
    @SerialName("kind") val kindValue: String = "photo",
    val mime: String = "",
    @SerialName("file_name") val fileName: String = "",
    @SerialName("file_size") val fileSize: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    @SerialName("taken_at") val takenAt: String = "",
    @SerialName("duration_ms") val durationMs: Int = 0,
    @SerialName("album_id") val albumId: String = "",
    @SerialName("album_name") val albumName: String = "",
    @SerialName("thumbnail_url") val thumbnailUrl: String = "",
    @SerialName("preview_url") val previewUrl: String = "",
    @SerialName("original_url") val originalUrl: String = "",
    @SerialName("video_url") val videoUrl: String? = null,
    val camera: String? = null,
    val exposure: String? = null,
    @SerialName("f_number") val fNumber: Float? = null,
    val iso: Int? = null,
    @SerialName("focal_length") val focalLength: Float? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
) {
    val kind: KlosPhotoKind
        get() = when (kindValue) {
            "video" -> KlosPhotoKind.Video
            "live" -> KlosPhotoKind.Live
            "motion" -> KlosPhotoKind.Motion
            else -> KlosPhotoKind.Photo
        }

    /** A still that carries a short motion clip (Live Photo or Motion Photo). */
    val hasMotion: Boolean get() = (kind == KlosPhotoKind.Live || kind == KlosPhotoKind.Motion) && videoUrl != null
    val isVideo: Boolean get() = kind == KlosPhotoKind.Video

    /** `yyyy-MM-dd` of [takenAt], used to group the timeline by day. */
    val day: String get() = takenAt.take(10)

    val downloadUrl: String get() = originalUrl + (if ('?' in originalUrl) "&" else "?") + "download=1"

    internal fun resolved(serverUrl: String) = copy(
        thumbnailUrl = resolveArtworkUrl(thumbnailUrl, serverUrl),
        previewUrl = resolveArtworkUrl(previewUrl, serverUrl),
        originalUrl = resolveArtworkUrl(originalUrl, serverUrl),
        videoUrl = videoUrl?.let { resolveArtworkUrl(it, serverUrl) },
    )
}

@Serializable
data class KlosPhotoTimelinePage(
    val items: List<KlosPhotoAsset> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

@Serializable
data class KlosPhotoAlbum(
    val id: String,
    val name: String = "",
    val count: Int = 0,
    val newest: String? = null,
    val oldest: String? = null,
    @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
)

@Serializable
data class KlosPhotoAlbums(
    val name: String = "",
    val albums: List<KlosPhotoAlbum> = emptyList(),
)

class KlosPhotoApi(
    private val client: HttpClient,
    private val tokens: TokenManager,
) {
    suspend fun timeline(
        libraryId: Int,
        cursor: String? = null,
        album: String? = null,
        filter: KlosPhotoFilter = KlosPhotoFilter.All,
        limit: Int = 200,
    ): Result<KlosPhotoTimelinePage> = call { scope ->
        val page: KlosPhotoTimelinePage = get("/api/v2/photos/libraries/$libraryId/timeline", scope) {
            parameter("limit", limit)
            cursor?.let { parameter("cursor", it) }
            album?.let { parameter("album", it) }
            filter.wire?.let { parameter("kind", it) }
        }
        page.copy(items = page.items.map { it.resolved(scope.serverUrl) })
    }

    suspend fun albums(libraryId: Int, parent: String? = null): Result<KlosPhotoAlbums> = call { scope ->
        val albums: KlosPhotoAlbums = get("/api/v2/photos/libraries/$libraryId/albums", scope) {
            parent?.let { parameter("parent", it) }
        }
        albums.copy(albums = albums.albums.map { a -> a.copy(thumbnailUrl = a.thumbnailUrl?.let { resolveArtworkUrl(it, scope.serverUrl) }) })
    }

    private suspend fun <T> call(block: suspend (org.siloserver.silo.network.AuthScopeSnapshot) -> T): Result<T> {
        val scope = tokens.snapshotCurrentScope() ?: return Result.failure(IllegalStateException("signed out"))
        return runCatching { block(scope) }
    }

    private suspend inline fun <reified T> get(
        path: String,
        scope: org.siloserver.silo.network.AuthScopeSnapshot,
        crossinline params: io.ktor.client.request.HttpRequestBuilder.() -> Unit,
    ): T {
        val response = client.get(path) {
            authScope(scope)
            requireSiloAuth()
            params()
        }
        if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
        return response.body()
    }
}
