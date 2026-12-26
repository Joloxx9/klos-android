package org.siloserver.silo.klos.onscreen

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.siloserver.silo.network.TokenManager
import org.siloserver.silo.network.authScope
import org.siloserver.silo.network.requireSiloAuth
import org.siloserver.silo.network.resolveArtworkUrl

@Serializable
data class KlosOnScreenPerson(
    val id: String? = null,
    val name: String,
    val character: String? = null,
    @SerialName("photo_url") val photoUrl: String? = null,
)

/** [people] are positions in [KlosOnScreen.people]; times are seconds from the start of the file. */
@Serializable
data class KlosOnScreenSegment(
    val start: Double,
    val end: Double,
    val people: List<Int> = emptyList(),
)

/** Who of the cast is on screen in one file, and when (a Kłos server's `internal/onscreen`). */
@Serializable
data class KlosOnScreen(
    val people: List<KlosOnScreenPerson> = emptyList(),
    val segments: List<KlosOnScreenSegment> = emptyList(),
) {
    fun at(seconds: Double): List<KlosOnScreenPerson> =
        segments.firstOrNull { seconds >= it.start && seconds < it.end }
            ?.people.orEmpty()
            .mapNotNull(people::getOrNull)
}

class KlosOnScreenApi(
    private val client: HttpClient,
    private val tokens: TokenManager,
) {
    /**
     * Null when there is nothing to show: the file has not been analysed, the
     * server is a plain Silo without this route, or it could not be reached.
     */
    suspend fun read(contentId: String, fileId: Int): KlosOnScreen? {
        val scope = tokens.snapshotCurrentScope() ?: return null
        return try {
            val response = client.get("/api/v2/watch/${contentId.encodeURLPathPart()}/onscreen") {
                authScope(scope)
                requireSiloAuth()
                parameter("file_id", fileId)
            }
            if (!response.status.isSuccess()) return null
            val found: KlosOnScreen = response.body()
            found.copy(
                people = found.people.map { person ->
                    person.copy(photoUrl = person.photoUrl?.let { resolveArtworkUrl(it, scope.serverUrl) })
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
