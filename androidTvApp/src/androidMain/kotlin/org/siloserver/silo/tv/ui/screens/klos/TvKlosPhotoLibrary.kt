@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)

package org.siloserver.silo.tv.ui.screens.klos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import org.koin.compose.koinInject
import org.siloserver.silo.common.klos.KlosMotionVideo
import org.siloserver.silo.common.klos.KlosPhotoVideoPlayer
import org.siloserver.silo.klos.photos.KlosPhotoAlbum
import org.siloserver.silo.klos.photos.KlosPhotoAlbums
import org.siloserver.silo.klos.photos.KlosPhotoApi
import org.siloserver.silo.klos.photos.KlosPhotoAsset
import org.siloserver.silo.klos.photos.KlosPhotoFilter
import org.siloserver.silo.klos.photos.KlosPhotoText
import org.siloserver.silo.klos.photos.KlosPhotoTimeline
import org.siloserver.silo.model.personal.UserLibrary

@Composable
private fun tvKlosLanguage(): String =
    LocalContext.current.resources.configuration.locales.get(0)?.language ?: "en"

private enum class TvKlosPhotoTab { Photos, Albums }

/** The Photos tab on TV: a focusable timeline, albums and a full-screen viewer. */
@Composable
fun TvKlosPhotoLibrary(
    library: UserLibrary?,
    emptyConfirmed: Boolean,
    modifier: Modifier = Modifier,
) {
    val lang = tvKlosLanguage()
    if (library == null) {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            if (emptyConfirmed) Text(KlosPhotoText.get("noLibraries", lang), style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    var tab by rememberSaveable(library.id) { mutableStateOf(TvKlosPhotoTab.Photos) }
    var filter by rememberSaveable(library.id) { mutableStateOf(KlosPhotoFilter.All) }
    val trail = remember(library.id) { mutableStateListOf<Pair<String, String>>() }
    var viewer by remember { mutableStateOf<Pair<KlosPhotoTimeline, Int>?>(null) }

    BackHandler(enabled = viewer == null && tab == TvKlosPhotoTab.Albums && trail.isNotEmpty()) {
        trail.removeAt(trail.lastIndex)
    }

    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().padding(start = 48.dp, end = 48.dp, top = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TvKlosChip(KlosPhotoText.get("photos", lang), tab == TvKlosPhotoTab.Photos) { tab = TvKlosPhotoTab.Photos }
                TvKlosChip(KlosPhotoText.get("albums", lang), tab == TvKlosPhotoTab.Albums) { tab = TvKlosPhotoTab.Albums }
                Spacer(Modifier.width(24.dp))
                if (tab == TvKlosPhotoTab.Photos) {
                    KlosPhotoFilter.entries.forEach { value ->
                        TvKlosChip(KlosPhotoText.filterLabel(value, lang), filter == value) { filter = value }
                    }
                } else if (trail.isNotEmpty()) {
                    Text(
                        trail.joinToString(" › ") { it.second },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            when (tab) {
                TvKlosPhotoTab.Photos -> TvKlosTimelineGrid(
                    libraryId = library.id,
                    album = null,
                    filter = filter,
                    albums = emptyList(),
                    onEnter = {},
                    onOpen = { timeline, index -> viewer = timeline to index },
                )
                TvKlosPhotoTab.Albums -> TvKlosAlbumBrowser(
                    libraryId = library.id,
                    parent = trail.lastOrNull()?.first,
                    onEnter = { trail.add(it.id to it.name) },
                    onOpen = { timeline, index -> viewer = timeline to index },
                )
            }
        }
        viewer?.let { (timeline, index) ->
            TvKlosPhotoViewer(timeline, index, onDismiss = { viewer = null })
        }
    }
}

@Composable
private fun TvKlosChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f) else Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = MaterialTheme.colorScheme.onSurface,
            focusedContentColor = MaterialTheme.colorScheme.surface,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
    }
}

@Composable
private fun TvKlosTimelineGrid(
    libraryId: Int,
    album: String?,
    filter: KlosPhotoFilter,
    albums: List<KlosPhotoAlbum>,
    onEnter: (KlosPhotoAlbum) -> Unit,
    onOpen: (KlosPhotoTimeline, Int) -> Unit,
) {
    val api = koinInject<KlosPhotoApi>()
    val scope = rememberCoroutineScope()
    val lang = tvKlosLanguage()
    val timeline = remember(libraryId, album, filter) { KlosPhotoTimeline(api, scope, libraryId, album, filter) }
    LaunchedEffect(timeline) { timeline.reload() }
    val state by timeline.state.collectAsState()
    val gridState = rememberLazyGridState()
    LaunchedEffect(gridState, timeline) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to gridState.layoutInfo.totalItemsCount }
            .collect { (last, total) -> if (last != null && total > 0 && last >= total - 24) timeline.loadMore() }
    }
    when {
        !state.loaded && state.failed -> TvKlosMessage(KlosPhotoText.get("error", lang), retry = timeline::reload)
        !state.loaded -> Box(Modifier.fillMaxSize())
        state.assets.isEmpty() && albums.isEmpty() -> TvKlosMessage(KlosPhotoText.get("empty", lang), KlosPhotoText.get("emptyBody", lang))
        else -> LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(6),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(albums, key = { "album-${it.id}" }) { item -> TvKlosAlbumCard(item, lang) { onEnter(item) } }
            var offset = 0
            state.days.forEach { day ->
                val start = offset
                item(key = "day-${day.day}", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        KlosPhotoText.dayTitle(day.day, lang),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                items(day.assets, key = { "a-${it.id}" }) { asset ->
                    val index = start + day.assets.indexOf(asset)
                    TvKlosTile(asset) { onOpen(timeline, index) }
                }
                offset += day.assets.size
            }
            if (state.failed) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row { TvKlosChip(KlosPhotoText.get("retry", lang), false) { timeline.loadMore(retry = true) } }
                }
            }
        }
    }
}

@Composable
private fun TvKlosTile(asset: KlosPhotoAsset, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.aspectRatio(1f),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
        colors = ClickableSurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(asset.thumbnailUrl, asset.fileName, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            when {
                asset.isVideo -> Row(
                    Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PlayCircle, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    if (asset.durationMs > 0) {
                        Text(" " + KlosPhotoText.duration(asset.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
                asset.hasMotion -> Icon(
                    Icons.Filled.MotionPhotosOn,
                    null,
                    tint = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(2.dp).size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TvKlosAlbumBrowser(
    libraryId: Int,
    parent: String?,
    onEnter: (KlosPhotoAlbum) -> Unit,
    onOpen: (KlosPhotoTimeline, Int) -> Unit,
) {
    val api = koinInject<KlosPhotoApi>()
    val lang = tvKlosLanguage()
    var albums by remember(libraryId, parent) { mutableStateOf<KlosPhotoAlbums?>(null) }
    var failed by remember(libraryId, parent) { mutableStateOf(false) }
    var attempt by remember(libraryId, parent) { mutableIntStateOf(0) }
    LaunchedEffect(libraryId, parent, attempt) {
        failed = false
        api.albums(libraryId, parent).onSuccess { albums = it }.onFailure { failed = true }
    }
    val loaded = albums
    when {
        loaded == null && failed -> TvKlosMessage(KlosPhotoText.get("error", lang), retry = { attempt++ })
        loaded == null -> Box(Modifier.fillMaxSize())
        parent == null -> if (loaded.albums.isEmpty()) {
            TvKlosMessage(KlosPhotoText.get("noAlbums", lang))
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(loaded.albums, key = { it.id }) { album -> TvKlosAlbumCard(album, lang) { onEnter(album) } }
            }
        }
        // Inside an album: the albums in it first, then its own photos.
        else -> TvKlosTimelineGrid(
            libraryId = libraryId,
            album = parent,
            filter = KlosPhotoFilter.All,
            albums = loaded.albums,
            onEnter = onEnter,
            onOpen = onOpen,
        )
    }
}

@Composable
private fun TvKlosAlbumCard(album: KlosPhotoAlbum, lang: String, onClick: () -> Unit) {
    Column {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
            colors = ClickableSurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val thumb = album.thumbnailUrl
                if (thumb != null) {
                    AsyncImage(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(40.dp))
                }
            }
        }
        Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text("${album.count} ${KlosPhotoText.get("items", lang)}", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TvKlosMessage(title: String, body: String? = null, retry: (() -> Unit)? = null) {
    val lang = tvKlosLanguage()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(56.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
        body?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
        retry?.let {
            Spacer(Modifier.size(12.dp))
            TvKlosChip(KlosPhotoText.get("retry", lang), false, it)
        }
    }
}

/**
 * Full-screen viewer. Left/Right step through the assets, Down shows the
 * details, OK replays a Live or Motion Photo and pauses or resumes a video.
 * Back closes the details, then the viewer.
 */
@Composable
private fun TvKlosPhotoViewer(timeline: KlosPhotoTimeline, startIndex: Int, onDismiss: () -> Unit) {
    val lang = tvKlosLanguage()
    // The live list, so stepping goes on past what the grid had loaded.
    val state by timeline.state.collectAsState()
    val assets = state.assets
    var index by remember { mutableIntStateOf(startIndex) }
    var info by remember { mutableStateOf(false) }
    val asset = assets.getOrNull(index) ?: return
    var motion by remember(asset.id) { mutableStateOf(asset.hasMotion) }
    var playing by remember(asset.id) { mutableStateOf(true) }
    LaunchedEffect(index, assets.size) { if (index >= assets.size - 10) timeline.loadMore() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler { if (info) info = false else onDismiss() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { if (index > 0) { index--; info = false }; true }
                    Key.DirectionRight -> { if (index < assets.size - 1) { index++; info = false }; true }
                    // Arrows never leave the viewer for the grid underneath.
                    Key.DirectionDown -> { if (!asset.isVideo) info = true; true }
                    Key.DirectionUp -> { info = false; true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause -> when {
                        asset.isVideo -> { playing = !playing; true }
                        asset.hasMotion -> { motion = true; true }
                        else -> false
                    }
                    else -> false
                }
            }
            .focusable(),
    ) {
        val video = asset.videoUrl
        if (asset.isVideo && video != null) {
            KlosPhotoVideoPlayer(url = video, modifier = Modifier.fillMaxSize(), playing = playing)
        } else {
            AsyncImage(asset.previewUrl, asset.fileName, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            if (asset.hasMotion && video != null && motion) {
                KlosMotionVideo(url = video, playing = true, onEnded = { motion = false }, modifier = Modifier.fillMaxSize())
            }
        }
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 48.dp, top = 24.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(KlosPhotoText.dateTime(asset.takenAt, lang), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text("${index + 1} / ${assets.size}" + (if (asset.albumName.isNotEmpty()) " · ${asset.albumName}" else ""), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        }
        if (asset.hasMotion) {
            Text(
                KlosPhotoText.get("live", lang),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 24.dp, end = 48.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        if (info) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.8f)).padding(horizontal = 48.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TvKlosInfoLine(KlosPhotoText.get("file", lang), asset.fileName)
                val dims = if (asset.width > 0 && asset.height > 0) " · ${asset.width}×${asset.height}" else ""
                TvKlosInfoLine(KlosPhotoText.get("size", lang), KlosPhotoText.fileSize(asset.fileSize) + dims)
                val exposure = listOfNotNull(
                    asset.fNumber?.let { "ƒ/$it" },
                    asset.exposure?.let { "${it}s" },
                    asset.iso?.let { "ISO $it" },
                    asset.focalLength?.let { "${it}mm" },
                ).joinToString(" · ")
                TvKlosInfoLine(KlosPhotoText.get("camera", lang), listOfNotNull(asset.camera, exposure.ifEmpty { null }).joinToString(" · "))
                val lat = asset.latitude
                val lon = asset.longitude
                if (lat != null && lon != null) TvKlosInfoLine(KlosPhotoText.get("location", lang), "$lat, $lon")
            }
        }
    }
}

@Composable
private fun TvKlosInfoLine(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row {
        Text(label, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(140.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.bodyMedium)
    }
}
