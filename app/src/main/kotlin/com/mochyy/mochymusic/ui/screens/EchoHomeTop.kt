// EchoHomeTop.kt

package com.mochyy.mochymusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.models.ArtistGroup
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.module.catalog.CatalogItem
import com.mochyy.mochymusic.module.catalog.SongItem
import com.mochyy.mochymusic.module.catalog.WatchEndpoint
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.viewmodels.DailyDiscoverItem

/** one cover in the Echo home's carousel: what it shows and what its Play Now button does */
private class EchoCard(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val play: (PlayerConnection, NavController) -> Unit,
)

private fun Song.echoCard(prefix: String) = EchoCard(
    key = "$prefix${id}",
    title = song.title,
    subtitle = artists.joinToString(", ") { it.name },
    imageUrl = song.thumbnailUrl,
    play = { player, _ -> player.playQueue(YouTubeQueue(WatchEndpoint(videoId = id), toMediaMetadata())) },
)

private fun SongItem.echoCard(prefix: String) = EchoCard(
    key = "$prefix${id}",
    title = title,
    subtitle = artists.joinToString(", ") { it.name },
    imageUrl = thumbnail,
    play = { player, _ -> player.playQueue(YouTubeQueue(endpoint ?: WatchEndpoint(videoId = id), toMediaMetadata())) },
)

private fun ArtistGroup.echoCard(): EchoCard {
    val firstSong = items.filterIsInstance<SongItem>().firstOrNull()
    return EchoCard(
        key = "artist_${artistId ?: artistName}",
        title = artistName,
        subtitle = firstSong?.title.orEmpty(),
        imageUrl = artistThumbnailUrl ?: firstSong?.thumbnail,
        play = { player, nav ->
            when {
                firstSong != null -> player.playQueue(
                    YouTubeQueue(firstSong.endpoint ?: WatchEndpoint(videoId = firstSong.id), firstSong.toMediaMetadata()),
                )
                artistId != null -> nav.navigate("artist/$artistId")
            }
        },
    )
}

private enum class EchoTab(val label: Int) {
    All(R.string.home_echo_all),
    NewArtists(R.string.home_echo_new_artists),
    HotTracks(R.string.home_echo_hot_tracks),
}

/**
 * The Echo home's top: a big headline, three filter chips and a row of large cover cards you swipe through,
 * each with a Play Now button. Built from what Home already loaded, nothing here fetches anything.
 */
@Composable
fun EchoHomeTop(
    mine: List<Song>,
    discover: List<DailyDiscoverItem>?,
    hotSongs: List<Song>,
    hotItems: List<CatalogItem>?,
    artists: List<ArtistGroup>?,
    playerConnection: PlayerConnection,
    navController: NavController,
    modifier: Modifier = Modifier,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = EchoTab.entries[tabIndex.coerceIn(0, EchoTab.entries.lastIndex)]

    val allCards = remember(mine, discover) {
        buildList {
            mine.forEach { add(it.echoCard("mine_")) }
            discover?.forEach { d -> (d.recommendation as? SongItem)?.let { add(it.echoCard("disc_")) } }
        }.filter { !it.imageUrl.isNullOrEmpty() }.distinctBy { it.key.substringAfter('_') }.take(14)
    }
    val artistCards = remember(artists) {
        artists.orEmpty().map { it.echoCard() }.filter { !it.imageUrl.isNullOrEmpty() }.distinctBy { it.key }.take(14)
    }
    val hotCards = remember(hotSongs, hotItems) {
        buildList {
            hotSongs.forEach { add(it.echoCard("hot_")) }
            hotItems?.filterIsInstance<SongItem>()?.forEach { add(it.echoCard("hit_")) }
        }.filter { !it.imageUrl.isNullOrEmpty() }.distinctBy { it.key.substringAfter('_') }.take(14)
    }
    val cards = when (tab) {
        EchoTab.All -> allCards
        EchoTab.NewArtists -> artistCards
        EchoTab.HotTracks -> hotCards
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.home_echo_headline),
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.5).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(20.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(EchoTab.entries.toList()) { entry ->
                EchoChip(
                    label = stringResource(entry.label),
                    selected = entry == tab,
                    onClick = { tabIndex = entry.ordinal },
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        if (cards.isEmpty()) {
            // nothing loaded for this chip yet: keep the space so the page below doesn't jump
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .height(CardHeight)
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)),
            )
        } else {
            val pagerState = rememberPagerState { cards.size }
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 24.dp),
                pageSpacing = 12.dp,
                key = { page -> cards[page].key },
            ) { page ->
                EchoCardView(
                    card = cards[page],
                    onPlay = { cards[page].play(playerConnection, navController) },
                )
            }
        }
    }
}

private val CardHeight = 440.dp
private val CardShape = RoundedCornerShape(32.dp)

@Composable
private fun EchoChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(50))
            .background(ink.copy(alpha = if (selected) 0.16f else 0.07f))
            .border(1.dp, ink.copy(alpha = if (selected) 0.28f else 0.12f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 26.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun EchoCardView(card: EchoCard, onPlay: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(CardHeight)
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AsyncImage(
            model = card.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // a soft dark fade at the top and the bottom keeps the white title and the button readable on any cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.28f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.6f),
                    ),
                ),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 22.dp, start = 20.dp, end = 20.dp),
        ) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.subtitle.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = card.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .height(60.dp)
                .width(216.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .clickable(onClick = onPlay),
        ) {
            Icon(
                painter = painterResource(R.drawable.play),
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.home_echo_play_now),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = Color.Black,
            )
        }
    }
}
