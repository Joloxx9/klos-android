package org.siloserver.silo.klos.photos

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One day of the timeline, newest first. */
data class KlosPhotoDay(val day: String, val assets: List<KlosPhotoAsset>)

data class KlosPhotoTimelineState(
    val assets: List<KlosPhotoAsset> = emptyList(),
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val failed: Boolean = false,
    val endReached: Boolean = false,
) {
    val days: List<KlosPhotoDay>
        get() = assets.groupBy { it.day }.map { (day, items) -> KlosPhotoDay(day, items) }
}

/**
 * Pages one library's timeline (optionally one album or one kind) with the
 * server's keyset cursor. Phone and TV both drive it from a composition scope.
 */
class KlosPhotoTimeline(
    private val api: KlosPhotoApi,
    private val scope: CoroutineScope,
    val libraryId: Int,
    val album: String? = null,
    val filter: KlosPhotoFilter = KlosPhotoFilter.All,
) {
    private val _state = MutableStateFlow(KlosPhotoTimelineState())
    val state: StateFlow<KlosPhotoTimelineState> = _state.asStateFlow()
    private var cursor: String? = null
    private var job: Job? = null

    fun reload() {
        job?.cancel()
        cursor = null
        _state.value = KlosPhotoTimelineState(loading = true)
        job = scope.launch { fetch(reset = true) }
    }

    /** Loads the next page. After a failure only an explicit [retry] asks again, so scrolling never hammers the server. */
    fun loadMore(retry: Boolean = false) {
        val current = _state.value
        if (current.loading || current.endReached || !current.loaded) return
        if (current.failed && !retry) return
        _state.update { it.copy(loading = true, failed = false) }
        job = scope.launch { fetch(reset = false) }
    }

    private suspend fun fetch(reset: Boolean) {
        api.timeline(libraryId, cursor = cursor, album = album, filter = filter)
            .onSuccess { page ->
                cursor = page.nextCursor
                _state.update {
                    it.copy(
                        assets = (if (reset) page.items else it.assets + page.items).distinctBy { a -> a.id },
                        loading = false,
                        loaded = true,
                        failed = false,
                        endReached = page.nextCursor.isNullOrEmpty(),
                    )
                }
            }
            .onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                _state.update { it.copy(loading = false, failed = true, loaded = it.loaded || reset.not()) }
            }
    }
}
