package com.mochyy.mochymusic.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalArtworkColor
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.ui.player.styles.DiscCover
import com.mochyy.mochymusic.ui.player.styles.DiscTransport
import com.mochyy.mochymusic.ui.player.styles.rememberDurationMs
import com.mochyy.mochymusic.ui.player.styles.rememberLivePosition
import com.mochyy.mochymusic.ui.player.styles.rememberStyleTrack

/** the Disc card on the home hero: the playing song as a big disc with its seek ring, play and skip under it */
@Immutable
data object DiscHeroItem : HeroCarouselItem {
    override fun label(isPlaying: Boolean): HeroLabel = HeroLabel("Disc")
    override val mainText: String = "Disc"
    override val subText: String = ""
    override val thumbnailUrl: String? = null
    override val mediaId: String? = null
    override val songTitle: String? = null
    override val artistName: String? = null
    override val albumTitle: String? = null
    override fun onPlay(playerConnection: PlayerConnection, navController: NavController) = Unit
}

@Composable
internal fun DiscHeroPage(modifier: Modifier = Modifier) {
    // on home the player sheet is closed, which would freeze the ring, so tell it the disc is showing
    androidx.compose.runtime.CompositionLocalProvider(
        com.mochyy.mochymusic.ui.player.styles.LocalStyleShowing provides { true },
    ) { DiscHeroContent(modifier) }
}

@Composable
private fun DiscHeroContent(modifier: Modifier) {
    val connection = LocalPlayerConnection.current
    val track = rememberStyleTrack()
    val position = rememberLivePosition()
    val duration = rememberDurationMs()
    val playing = connection?.uiState?.transportState?.collectAsState()?.value?.isPlaying == true
    val live = connection != null && track.title.isNotEmpty()

    val seed = LocalArtworkColor.current
    val accent = remember(seed) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed.toArgb(), hsl)
        Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1].coerceIn(0.45f, 0.7f), 0.42f)))
    }

    BoxWithConstraints(modifier.fillMaxSize().background(Color(0xFF151515))) {
        val disc = (maxHeight * 0.52f).coerceAtMost(maxWidth - 80.dp).coerceAtLeast(120.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            DiscCover(track.artwork, position, duration, live, Modifier.size(disc))
            Spacer(Modifier.height(12.dp))
            Text(
                track.title.ifEmpty { "Nothing playing" },
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Text(
                track.artist.uppercase(),
                color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            DiscTransport(
                playing = playing, accent = accent,
                onBack = { connection?.seekToPrevious() },
                onToggle = { connection?.togglePlayPause() },
                onNext = { connection?.seekToNext() },
            )
        }
    }
}
