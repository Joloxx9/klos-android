package org.siloserver.silo.android.ui.screens.klos

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

@Composable
internal fun klosLanguage(): String =
    LocalContext.current.resources.configuration.locales.get(0)?.language ?: "en"

private enum class KlosPhotoTab { Photos, Albums }

/** A Kłos photo library inside the Libraries tab: the timeline, albums and the viewer. */
@Composable
fun KlosPhotoLibrary(
    libraryId: Int,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    val lang = klosLanguage()
    var tab by rememberSaveable(libraryId) { mutableStateOf(KlosPhotoTab.Photos) }
    var filter by rememberSaveable(libraryId) { mutableStateOf(KlosPhotoFilter.All) }
    // Album trail as (id, name) pairs; empty is the library's top level.
    val trail = remember(libraryId) { mutableStateListOf<Pair<String, String>>() }
    var viewer by remember { mutableStateOf<Pair<KlosPhotoTimeline, Int>?>(null) }

    BackHandler(enabled = tab == KlosPhotoTab.Albums && trail.isNotEmpty()) { trail.removeAt(trail.lastIndex) }

    Column(modifier.fillMaxSize().padding(top = topInset)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                KlosPhotoTab.entries.forEachIndexed { index, value ->
                    SegmentedButton(
                        selected = tab == value,
                        onClick = { tab = value },
                        shape = SegmentedButtonDefaults.itemShape(index, KlosPhotoTab.entries.size),
                    ) {
                        Text(KlosPhotoText.get(if (value == KlosPhotoTab.Photos) "photos" else "albums", lang))
                    }
                }
            }
        }
        when (tab) {
            KlosPhotoTab.Photos -> {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KlosPhotoFilter.entries.forEach { value ->
                        FilterChip(
                            selected = filter == value,
                            onClick = { filter = value },
                            label = { Text(KlosPhotoText.filterLabel(value, lang)) },
                        )
                    }
                }
                KlosPhotoTimelineGrid(
                    libraryId = libraryId,
                    album = null,
                    filter = filter,
                    onOpen = { timeline, index -> viewer = timeline to index },
                )
            }
            KlosPhotoTab.Albums -> {
                if (trail.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { trail.removeAt(trail.lastIndex) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                        Text(
                            trail.last().second,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                KlosPhotoAlbumBrowser(
                    libraryId = libraryId,
                    parent = trail.lastOrNull()?.first,
                    onEnter = { album -> trail.add(album.id to album.name) },
                    onOpen = { timeline, index -> viewer = timeline to index },
                )
            }
        }
    }

    viewer?.let { (timeline, index) ->
        KlosPhotoViewer(timeline = timeline, startIndex = index, onDismiss = { viewer = null })
    }
}

@Composable
private fun KlosPhotoTimelineGrid(
    libraryId: Int,
    album: String?,
    filter: KlosPhotoFilter,
    onOpen: (KlosPhotoTimeline, Int) -> Unit,
    header: (LazyGridScope.() -> Unit)? = null,
) {
    val api = koinInject<KlosPhotoApi>()
    val scope = rememberCoroutineScope()
    val timeline = remember(libraryId, album, filter) { KlosPhotoTimeline(api, scope, libraryId, album, filter) }
    LaunchedEffect(timeline) { timeline.reload() }
    val state by timeline.state.collectAsState()
    val lang = klosLanguage()
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState, timeline) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to gridState.layoutInfo.totalItemsCount }
            .collect { (last, total) -> if (last != null && total > 0 && last >= total - 30) timeline.loadMore() }
    }

    when {
        !state.loaded && state.failed -> KlosPhotoMessage(KlosPhotoText.get("error", lang), retry = timeline::reload)
        !state.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else -> LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(96.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            header?.invoke(this)
            if (state.assets.isEmpty() && header == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    KlosPhotoMessage(KlosPhotoText.get("empty", lang), body = KlosPhotoText.get("emptyBody", lang))
                }
            }
            var offset = 0
            state.days.forEach { day ->
                val start = offset
                item(key = "day-${day.day}", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        KlosPhotoText.dayTitle(day.day, lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 6.dp),
                    )
                }
                items(day.assets, key = { "a-${it.id}" }) { asset ->
                    val index = start + day.assets.indexOf(asset)
                    KlosPhotoTile(asset, onClick = { onOpen(timeline, index) })
                }
                offset += day.assets.size
            }
            if (state.loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                    }
                }
            } else if (state.failed) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    KlosPhotoMessage(KlosPhotoText.get("error", lang), retry = { timeline.loadMore(retry = true) })
                }
            }
        }
    }
}

@Composable
private fun KlosPhotoTile(asset: KlosPhotoAsset, onClick: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = asset.thumbnailUrl,
            contentDescription = asset.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        KlosPhotoBadge(asset, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}

@Composable
internal fun KlosPhotoBadge(asset: KlosPhotoAsset, modifier: Modifier = Modifier) {
    when {
        asset.isVideo -> Row(
            modifier.background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            if (asset.durationMs > 0) {
                Spacer(Modifier.width(2.dp))
                Text(KlosPhotoText.duration(asset.durationMs), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        asset.hasMotion -> Icon(
            Icons.Filled.MotionPhotosOn,
            contentDescription = null,
            tint = Color.White,
            modifier = modifier.background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50)).padding(2.dp).size(14.dp),
        )
    }
}

@Composable
private fun KlosPhotoAlbumBrowser(
    libraryId: Int,
    parent: String?,
    onEnter: (KlosPhotoAlbum) -> Unit,
    onOpen: (KlosPhotoTimeline, Int) -> Unit,
) {
    val api = koinInject<KlosPhotoApi>()
    val lang = klosLanguage()
    var albums by remember(libraryId, parent) { mutableStateOf<KlosPhotoAlbums?>(null) }
    var failed by remember(libraryId, parent) { mutableStateOf(false) }
    var attempt by remember(libraryId, parent) { mutableStateOf(0) }
    LaunchedEffect(libraryId, parent, attempt) {
        failed = false
        api.albums(libraryId, parent).onSuccess { albums = it }.onFailure { failed = true }
    }
    val loaded = albums
    when {
        loaded == null && failed -> KlosPhotoMessage(KlosPhotoText.get("error", lang), retry = { attempt++ })
        loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        parent == null -> LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 120.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loaded.albums.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { KlosPhotoMessage(KlosPhotoText.get("noAlbums", lang)) }
            }
            items(loaded.albums, key = { it.id }) { album -> KlosAlbumCard(album, lang) { onEnter(album) } }
        }
        // Inside an album: its sub-albums, then the photos directly in it.
        else -> KlosPhotoTimelineGrid(
            libraryId = libraryId,
            album = parent,
            filter = KlosPhotoFilter.All,
            onOpen = onOpen,
            header = klosSubAlbumRows(loaded.albums, lang, onEnter),
        )
    }
}

private fun klosSubAlbumRows(
    albums: List<KlosPhotoAlbum>,
    lang: String,
    onEnter: (KlosPhotoAlbum) -> Unit,
): (LazyGridScope.() -> Unit)? {
    if (albums.isEmpty()) return null
    return {
        items(albums, key = { "album-${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { album ->
            Row(
                Modifier.fillMaxWidth().clickable { onEnter(album) }.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = album.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Column(Modifier.padding(start = 12.dp)) {
                    Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${album.count} ${KlosPhotoText.get("items", lang)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun KlosAlbumCard(album: KlosPhotoAlbum, lang: String, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (album.thumbnailUrl != null) {
                AsyncImage(album.thumbnailUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
            }
        }
        Text(album.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text("${album.count} ${KlosPhotoText.get("items", lang)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun KlosPhotoMessage(title: String, body: String? = null, retry: (() -> Unit)? = null) {
    val lang = klosLanguage()
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.titleMedium)
        body?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        retry?.let { TextButton(onClick = it) { Text(KlosPhotoText.get("retry", lang)) } }
    }
}

@Composable
private fun KlosPhotoViewer(timeline: KlosPhotoTimeline, startIndex: Int, onDismiss: () -> Unit) {
    // The live list, so swiping goes on past what the grid had loaded.
    val state by timeline.state.collectAsState()
    val assets = state.assets
    val lang = klosLanguage()
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = startIndex) { assets.size }
    var chrome by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage, assets.size) {
        if (pager.currentPage >= assets.size - 10) timeline.loadMore()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val shown = assets.getOrNull(page) ?: return@HorizontalPager
                KlosPhotoPage(
                    asset = shown,
                    current = pager.currentPage == page,
                    onTap = { chrome = !chrome },
                )
            }
            val asset = assets.getOrNull(pager.currentPage)
            if (chrome && asset != null) {
                Row(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.4f)).safeDrawingPadding().padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, KlosPhotoText.get("close", lang), tint = Color.White) }
                    Column(Modifier.weight(1f)) {
                        Text(KlosPhotoText.dateTime(asset.takenAt, lang), color = Color.White, style = MaterialTheme.typography.titleSmall)
                        if (asset.albumName.isNotEmpty()) {
                            Text(asset.albumName, color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }
                    IconButton(onClick = { shareAsset(context, asset) }) { Icon(Icons.Filled.Share, KlosPhotoText.get("share", lang), tint = Color.White) }
                    IconButton(onClick = { downloadAsset(context, asset) }) { Icon(Icons.Filled.Download, KlosPhotoText.get("download", lang), tint = Color.White) }
                    IconButton(onClick = { info = !info }) { Icon(Icons.Filled.Info, KlosPhotoText.get("info", lang), tint = Color.White) }
                }
            }
            if (info && asset != null) {
                KlosPhotoInfoPanel(asset, lang, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun KlosPhotoPage(asset: KlosPhotoAsset, current: Boolean, onTap: () -> Unit) {
    val videoUrl = asset.videoUrl
    if (asset.isVideo && videoUrl != null) {
        if (current) {
            KlosPhotoVideoPlayer(url = videoUrl, modifier = Modifier.fillMaxSize().safeDrawingPadding())
        } else {
            AsyncImage(asset.previewUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        return
    }
    var scale by remember(asset.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(asset.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(asset.id) { mutableFloatStateOf(0f) }
    // A Live or Motion Photo plays its clip once when it comes on screen, and again on a long press.
    var motion by remember(asset.id) { mutableStateOf(false) }
    LaunchedEffect(asset.id, current) { motion = current && asset.hasMotion }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(asset.id) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1f) { scale = 1f; offsetX = 0f; offsetY = 0f } else scale = 2.5f
                    },
                    onLongPress = { if (asset.hasMotion) motion = true },
                )
            }
            .pointerInput(asset.id) {
                // Pinch and, once zoomed, pan; a plain swipe is left to the pager.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoom = event.calculateZoom()
                        if (zoom != 1f || scale > 1f) {
                            val pan = event.calculatePan()
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            if (scale > 1f) {
                                // Never past the photo's own edges.
                                val maxX = size.width * (scale - 1f) / 2f
                                val maxY = size.height * (scale - 1f) / 2f
                                offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        val layer = Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offsetX
            translationY = offsetY
        }
        AsyncImage(
            model = asset.previewUrl,
            contentDescription = asset.fileName,
            contentScale = ContentScale.Fit,
            modifier = layer,
        )
        val clip = asset.videoUrl
        if (asset.hasMotion && clip != null && motion && current) {
            KlosMotionVideo(url = clip, playing = true, onEnded = { motion = false }, modifier = layer)
        }
        if (asset.hasMotion) {
            Text(
                KlosPhotoText.get("live", "en"),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .safeDrawingPadding()
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                    .clickable { motion = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun KlosPhotoInfoPanel(asset: KlosPhotoAsset, lang: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.75f))
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        KlosInfoLine(KlosPhotoText.get("taken", lang), KlosPhotoText.dateTime(asset.takenAt, lang))
        KlosInfoLine(KlosPhotoText.get("file", lang), asset.fileName)
        val dims = if (asset.width > 0 && asset.height > 0) " · ${asset.width}×${asset.height}" else ""
        KlosInfoLine(KlosPhotoText.get("size", lang), KlosPhotoText.fileSize(asset.fileSize) + dims)
        KlosInfoLine(KlosPhotoText.get("album", lang), asset.albumName)
        val exposure = listOfNotNull(
            asset.fNumber?.let { "ƒ/$it" },
            asset.exposure?.let { "${it}s" },
            asset.iso?.let { "ISO $it" },
            asset.focalLength?.let { "${it}mm" },
        ).joinToString(" · ")
        KlosInfoLine(KlosPhotoText.get("camera", lang), listOfNotNull(asset.camera, exposure.ifEmpty { null }).joinToString("\n"))
        val lat = asset.latitude
        val lon = asset.longitude
        if (lat != null && lon != null) {
            Text(
                "${KlosPhotoText.get("location", lang)}: $lat, $lon",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.clickable {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon"))) }
                },
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun shareAsset(context: Context, asset: KlosPhotoAsset) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, asset.originalUrl)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, null)) }
}

private fun downloadAsset(context: Context, asset: KlosPhotoAsset) {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
    runCatching {
        val request = DownloadManager.Request(Uri.parse(asset.downloadUrl))
        .setTitle(asset.fileName)
        .setMimeType(asset.mime.ifEmpty { null })
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(
            if (asset.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES,
            "Klos/${asset.fileName.ifEmpty { "photo-${asset.id}" }}",
        )
        manager.enqueue(request)
    }
}

@Composable
private fun KlosInfoLine(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row {
        Text(label, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(96.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.bodySmall)
    }
}
