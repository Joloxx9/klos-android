package org.siloserver.silo.common.klos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import org.koin.core.context.GlobalContext
import org.siloserver.silo.common.i18n.LocaleFormat
import org.siloserver.silo.klos.onscreen.KlosOnScreen
import org.siloserver.silo.klos.onscreen.KlosOnScreenApi
import org.siloserver.silo.klos.onscreen.KlosOnScreenPerson

private val Paper = Color(0xFFF5F2EC)
private val Ash = Color(0xFFB5B0A8)

/** A pause this long is one to look at the screen, not a seek. */
private const val SETTLE_MS = 400L

/** A television shows no more: nothing there scrolls without focus. */
private const val TV_PEOPLE = 6

/**
 * Who is on screen, for the phone and TV players to show while paused. The
 * server is asked on the first pause of a file; for one it has not analysed,
 * or a plain Silo server, nothing ever appears. It takes no focus.
 */
@Composable
fun KlosOnScreenPanel(
    contentId: String,
    /** The file playing from the server, or null for offline and local files. */
    fileId: Int?,
    positionSeconds: Double,
    paused: Boolean,
    modifier: Modifier = Modifier,
    television: Boolean = false,
) {
    var data by remember(contentId, fileId) { mutableStateOf<KlosOnScreen?>(null) }
    var asked by remember(contentId, fileId) { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(contentId, fileId, paused) {
        settled = false
        if (!paused || fileId == null || contentId.isEmpty()) return@LaunchedEffect
        delay(SETTLE_MS)
        if (!asked) {
            data = GlobalContext.get().get<KlosOnScreenApi>().read(contentId, fileId)
            asked = true
        }
        settled = true
    }
    val people = if (paused && settled) data?.at(positionSeconds).orEmpty() else emptyList()
    // Keeps the names in place while the panel fades out.
    var shown by remember { mutableStateOf(people) }
    if (people.isNotEmpty() && shown != people) shown = people
    AnimatedVisibility(visible = people.isNotEmpty(), enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        PeopleList(if (television) shown.take(TV_PEOPLE) else shown, television)
    }
}

@Composable
private fun PeopleList(people: List<KlosOnScreenPerson>, television: Boolean) {
    val pl = LocaleFormat.interfaceLocale().language == "pl"
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .width(if (television) 260.dp else 210.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xD9141416))
            .then(if (television) Modifier else Modifier.verticalScroll(scroll))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(
            text = if (pl) "Na ekranie" else "On screen",
            style = TextStyle(color = Ash, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        )
        people.forEach { person ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (television) 44.dp else 36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = person.name.take(1),
                        style = TextStyle(color = Paper, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    )
                    person.photoUrl?.let { url ->
                        AsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                Column(modifier = Modifier.padding(start = 10.dp)) {
                    BasicText(
                        text = person.name,
                        style = TextStyle(color = Paper, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    person.character?.takeIf { it.isNotBlank() }?.let { character ->
                        BasicText(
                            text = character,
                            style = TextStyle(color = Ash, fontSize = 12.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
