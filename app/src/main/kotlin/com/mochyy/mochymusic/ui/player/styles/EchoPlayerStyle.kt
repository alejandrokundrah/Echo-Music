package com.mochyy.mochymusic.ui.player.styles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalArtworkColor
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.player.MusicVolume
import com.mochyy.mochymusic.ui.player.rememberMusicVolume
import kotlin.math.roundToInt

// the Echo player: the cover fills the screen and melts into its own colour at the bottom, where the song, a volume pill and a play button between two ten second skips sit on frosted glass
private val EchoGlassFill = Color.White.copy(alpha = 0.14f)
private val EchoGlassEdge = Color.White.copy(alpha = 0.30f)
private const val SkipMs = 10_000L

@Composable
internal fun EchoPlayerStyle(actions: StyleActions, modifier: Modifier, preview: Boolean) {
    val tones = rememberStyleTones()
    val track = rememberStyleTrack()
    val position = rememberLivePosition(animated = !preview)
    val duration = rememberDurationMs()
    val connection = LocalPlayerConnection.current
    val playing = connection?.uiState?.transportState?.collectAsState()?.value?.isPlaying == true
    val liked = connection?.uiState?.trackInfo?.collectAsState()?.value?.liked == true
    val volume = rememberMusicVolume(listening = !preview)

    // the cover's hue, deep enough for white text and quiet enough to be a big flat area
    val seed = LocalArtworkColor.current
    val deep = remember(seed) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed.toArgb(), hsl)
        Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1].coerceIn(0.3f, 0.6f), 0.27f)))
    }

    StyleFrame(
        preview, modifier, tones,
        background = {
            Box(Modifier.fillMaxSize().background(deep)) {
                AsyncImage(
                    model = track.artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.84f).align(Alignment.TopCenter),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.3f),
                            0.2f to Color.Transparent,
                            0.5f to Color.Transparent,
                            0.78f to deep.copy(alpha = 0.92f),
                            1f to deep,
                        ),
                    ),
                )
            }
        },
    ) { landscape, menuOpen, setMenuOpen ->
        val insets = styleInsets(landscape)
        val controls: @Composable () -> Unit = {
            EchoControls(
                track = track,
                liked = liked,
                playing = playing,
                position = position,
                duration = duration,
                live = !preview,
                volume = volume,
                onLike = { connection?.toggleLike(); Unit },
                onPrevious = { connection?.seekToPrevious(); Unit },
                onNext = { connection?.seekToNext(); Unit },
                onToggle = { connection?.togglePlayPause(); Unit },
                onBack = { connection?.seekTo((position.positionMs() - SkipMs).coerceAtLeast(0L)); Unit },
                onForward = {
                    val end = if (duration > 0L) duration else Long.MAX_VALUE
                    connection?.seekTo((position.positionMs() + SkipMs).coerceAtMost(end))
                    Unit
                },
                onSeek = { connection?.seekTo(it); Unit },
            )
        }
        Box(Modifier.fillMaxSize()) {
            if (!landscape) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(
                            top = insets.top + 12.dp,
                            bottom = insets.bottom + 20.dp,
                            start = 20.dp + insets.start,
                            end = 20.dp + insets.end,
                        ),
                ) {
                    EchoTopBar(actions, menuOpen, setMenuOpen)
                    Spacer(Modifier.weight(1f))
                    controls()
                }
            } else {
                // on its side the cover keeps the left and the controls take the right over a darker fade
                Row(Modifier.fillMaxSize()) {
                    Spacer(Modifier.weight(0.42f))
                    Box(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.22f to deep.copy(alpha = 0.88f),
                                    1f to deep.copy(alpha = 0.96f),
                                ),
                            ),
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .padding(
                                    top = insets.top + 12.dp,
                                    bottom = insets.bottom + 12.dp,
                                    start = 28.dp,
                                    end = 20.dp + insets.end,
                                ),
                        ) {
                            EchoTopBar(actions, menuOpen, setMenuOpen)
                            Spacer(Modifier.weight(1f))
                            controls()
                        }
                    }
                }
            }
            StyleMenu(
                open = menuOpen,
                onOpenChange = setMenuOpen,
                tones = tones,
                actions = actions,
                atBottom = false,
                end = 20.dp + insets.end,
                edge = insets.top + 12.dp,
                buttonSize = 48.dp,
                showButton = false,
            )
        }
    }
}

// the back arrow and the ••• that opens the style's menu, each on a frosted circle
@Composable
private fun EchoTopBar(actions: StyleActions, menuOpen: Boolean, setMenuOpen: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        EchoRound(48.dp, onClick = { actions.onClose() }) {
            Icon(painterResource(R.drawable.arrow_back), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        EchoRound(48.dp, onClick = { setMenuOpen(!menuOpen) }) {
            Icon(painterResource(R.drawable.more_horiz), null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun EchoControls(
    track: StyleTrack,
    liked: Boolean,
    playing: Boolean,
    position: LivePosition,
    duration: Long,
    live: Boolean,
    volume: MusicVolume,
    onLike: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggle: () -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val shape = RoundedCornerShape(50)
            Box(
                Modifier
                    .widthIn(max = 180.dp)
                    .height(38.dp)
                    .clip(shape)
                    .background(EchoGlassFill)
                    .border(1.dp, EchoGlassEdge, shape)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    track.album.ifBlank { stringResource(R.string.pc_hero_now_playing) },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            EchoRound(40.dp, onClick = onLike) {
                Icon(
                    painterResource(if (liked) R.drawable.favorite else R.drawable.favorite_border),
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            EchoRound(40.dp, onClick = onPrevious) {
                Icon(painterResource(R.drawable.skip_previous), null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(8.dp))
            EchoRound(40.dp, onClick = onNext) {
                Icon(painterResource(R.drawable.skip_next), null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            track.title,
            color = Color.White,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            track.artist,
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        EchoSeek(position, duration, live, onSeek)
        Spacer(Modifier.height(10.dp))
        EchoVolume(volume)
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(50)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, EchoGlassEdge, shape)
                    .padding(8.dp),
            ) {
                EchoSkip(forward = false, onClick = onBack)
                Box(
                    Modifier.size(76.dp).clip(CircleShape).background(Color.White).clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(if (playing) R.drawable.pause else R.drawable.play),
                        null,
                        tint = Color.Black,
                        modifier = Modifier.size(32.dp),
                    )
                }
                EchoSkip(forward = true, onClick = onForward)
            }
        }
    }
}

// a ten second skip: the replay arrow with a 10 in it, turned the other way for forward
@Composable
private fun EchoSkip(forward: Boolean, onClick: () -> Unit) {
    EchoRound(62.dp, onClick = onClick) {
        Icon(
            painterResource(R.drawable.replay),
            null,
            tint = Color.White,
            modifier = Modifier.size(32.dp).graphicsLayer { scaleX = if (forward) -1f else 1f },
        )
        Text("10", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EchoRound(size: androidx.compose.ui.unit.Dp, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(EchoGlassFill)
            .border(1.dp, EchoGlassEdge, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// a thin line for where the song is, tap or drag it to move
@Composable
private fun EchoSeek(position: LivePosition, duration: Long, live: Boolean, onSeek: (Long) -> Unit) {
    var scrub by remember { mutableStateOf<Float?>(null) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(live, duration) {
                if (!live || duration <= 0L) return@pointerInput
                detectTapGestures { onSeek((it.x / size.width * duration).toLong().coerceIn(0L, duration)) }
            }
            .pointerInput(live, duration) {
                if (!live || duration <= 0L) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { scrub = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        scrub?.let { onSeek((it * duration).toLong().coerceIn(0L, duration)) }
                        scrub = null
                    },
                    onDragCancel = { scrub = null },
                ) { change, _ ->
                    change.consume()
                    scrub = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // read here, in the draw, so the line moves every frame without recomposing the player
            val fraction = scrub ?: if (live && duration > 0L) (position.positionMs().toFloat() / duration).coerceIn(0f, 1f) else 0.4f
            val stroke = 4.dp.toPx()
            val y = size.height / 2f
            drawLine(Color.White.copy(alpha = 0.26f), Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, cap = StrokeCap.Round)
            if (fraction > 0f) {
                drawLine(Color.White, Offset(0f, y), Offset(size.width * fraction, y), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

// the volume as a wide pill that fills as it grows, with its percentage riding the end of the fill
@Composable
private fun EchoVolume(volume: MusicVolume) {
    val shape = RoundedCornerShape(50)
    val level = volume.shown.coerceIn(0f, 1f)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, EchoGlassEdge, shape)
            .pointerInput(volume) {
                detectTapGestures {
                    volume.drag((it.x / size.width).coerceIn(0f, 1f))
                    volume.release()
                }
            }
            .pointerInput(volume) {
                detectHorizontalDragGestures(
                    onDragStart = { volume.drag((it.x / size.width).coerceIn(0f, 1f)) },
                    onDragEnd = { volume.release() },
                    onDragCancel = { volume.release() },
                ) { change, _ ->
                    change.consume()
                    volume.drag((change.position.x / size.width).coerceIn(0f, 1f))
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(maxWidth * level)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.22f))
                .border(1.dp, EchoGlassEdge, shape),
        )
        Text(
            stringResource(R.string.echo_player_volume),
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp),
        )
        val latest = (maxWidth - 120.dp).coerceAtLeast(96.dp)
        Text(
            "${(level * 100).roundToInt()}%",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (maxWidth * level - 64.dp).coerceAtLeast(96.dp).coerceAtMost(latest)),
        )
        Text(
            "100%",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 15.sp,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 24.dp),
        )
    }
}
