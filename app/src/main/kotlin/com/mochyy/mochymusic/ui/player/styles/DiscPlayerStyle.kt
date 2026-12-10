package com.mochyy.mochymusic.ui.player.styles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalArtworkColor
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.lyrics.LyricsEntry
import com.mochyy.mochymusic.lyrics.LyricsUtils
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// the Disc player: the title over a card of lyrics, one big play button between two round skip buttons, and the cover as a big disc with its seek ring on it,
// drag the white dot round the ring to scrub
private val DiscBackground = Color(0xFF151515)
private val DiscButtonFill = Color(0xFF262626)

@Composable
internal fun DiscPlayerStyle(actions: StyleActions, modifier: Modifier, preview: Boolean) {
    val tones = rememberStyleTones()
    val track = rememberStyleTrack()
    val position = rememberLivePosition(animated = !preview)
    val duration = rememberDurationMs()
    val lyrics = rememberStyleLyrics(readings = !preview)
    val connection = LocalPlayerConnection.current
    val playing = connection?.uiState?.transportState?.collectAsState()?.value?.isPlaying == true
    val liked = connection?.uiState?.trackInfo?.collectAsState()?.value?.liked == true

    // the cover's hue, kept saturated enough to read as a button colour on the dark screen
    val seed = LocalArtworkColor.current
    val accent = remember(seed) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed.toArgb(), hsl)
        Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1].coerceIn(0.45f, 0.7f), 0.42f)))
    }
    val backdrop = remember(accent) { androidx.compose.ui.graphics.lerp(DiscBackground, accent, 0.07f) }

    val index by remember(lyrics, position) {
        derivedStateOf { LyricsUtils.findCurrentLineIndex(lyrics.lines, position.positionMs()) }
    }

    StyleFrame(
        preview, modifier, tones,
        background = { Box(Modifier.fillMaxSize().background(backdrop)) },
    ) { landscape, menuOpen, setMenuOpen ->
        val insets = styleInsets(landscape)
        val skipBack = { connection?.seekToPrevious(); Unit }
        val skipNext = { connection?.seekToNext(); Unit }
        val toggle = { connection?.togglePlayPause(); Unit }
        val like = { connection?.toggleLike(); Unit }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val areaWidth = maxWidth
            val areaHeight = maxHeight
            if (!landscape) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = insets.top + 8.dp,
                            bottom = insets.bottom + 18.dp,
                            start = 20.dp + insets.start,
                            end = 20.dp + insets.end,
                        ),
                ) {
                    DiscHeader(track, actions, menuOpen, setMenuOpen, tones.ink)
                    Spacer(Modifier.height(8.dp))
                    DiscLyrics(
                        lines = lyrics.lines,
                        index = index,
                        ink = tones.ink,
                        modifier = Modifier.fillMaxWidth().height((areaHeight * 0.21f).coerceIn(120.dp, 180.dp)),
                    )
                    Spacer(Modifier.height(14.dp))
                    DiscTransport(playing, accent, skipBack, toggle, skipNext)
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                        val disc = minOf(maxWidth * 0.8f, maxHeight)
                        Row(
                            Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DiscButton(40.dp, DiscButtonFill, skipNext) { BlockGlyph(Color.White.copy(alpha = 0.8f)) }
                            Spacer(Modifier.weight(1f))
                            LikeButton(liked, like)
                        }
                        DiscCover(
                            url = track.artwork,
                            position = position,
                            duration = duration,
                            live = !preview,
                            modifier = Modifier.align(Alignment.BottomCenter).size(disc),
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = insets.top + 8.dp,
                            bottom = insets.bottom + 12.dp,
                            start = 20.dp + insets.start,
                            end = 20.dp + insets.end,
                        ),
                ) {
                    Box(Modifier.weight(0.42f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        DiscCover(
                            url = track.artwork,
                            position = position,
                            duration = duration,
                            live = !preview,
                            modifier = Modifier.size(minOf(areaHeight - 24.dp, areaWidth * 0.4f)),
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(0.58f).fillMaxHeight(),
                    ) {
                        DiscHeader(track, actions, menuOpen, setMenuOpen, tones.ink)
                        Spacer(Modifier.height(6.dp))
                        DiscLyrics(lyrics.lines, index, tones.ink, Modifier.fillMaxWidth().weight(1f))
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            LikeButton(liked, like)
                            DiscTransport(playing, accent, skipBack, toggle, skipNext)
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
                edge = insets.top + 8.dp,
                buttonSize = 40.dp,
                showButton = false,
            )
        }
    }
}

// the back arrow, the artist small over the title, the ••• that opens the style's menu
@Composable
private fun DiscHeader(
    track: StyleTrack,
    actions: StyleActions,
    menuOpen: Boolean,
    setMenuOpen: (Boolean) -> Unit,
    ink: Color,
) {
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        Icon(
            painter = painterResource(R.drawable.undo),
            contentDescription = null,
            tint = ink,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(40.dp)
                .clip(CircleShape)
                .clickable { actions.onClose() }
                .padding(9.dp),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 52.dp),
        ) {
            Text(
                track.artist.uppercase(),
                color = ink.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.title,
                color = ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painter = painterResource(R.drawable.more_horiz),
            contentDescription = null,
            tint = ink,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(40.dp)
                .clip(CircleShape)
                .clickable { setMenuOpen(!menuOpen) }
                .padding(8.dp),
        )
    }
}

// five lines at a time, the one being sung bright and bold, the ones around it fading away
@Composable
private fun DiscLyrics(lines: List<LyricsEntry>, index: Int, ink: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), shape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (lines.isEmpty()) {
            Text("♪", color = ink.copy(alpha = 0.35f), fontSize = 22.sp)
        } else {
            val now = index.coerceAtLeast(0)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                for (offset in -2..2) {
                    val line = lines.getOrNull(now + offset)
                    if (line == null) {
                        Spacer(Modifier.height(18.dp))
                    } else {
                        val strength = when (kotlin.math.abs(offset)) { 0 -> 1f; 1 -> 0.5f; else -> 0.2f }
                        Text(
                            line.text,
                            color = ink.copy(alpha = strength),
                            fontSize = if (offset == 0) 15.sp else 13.sp,
                            fontWeight = if (offset == 0) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// the big play button in the cover's colour with a skip circle either side, a little lower
@Composable
private fun DiscTransport(playing: Boolean, accent: Color, onBack: () -> Unit, onToggle: () -> Unit, onNext: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
        DiscButton(56.dp, DiscButtonFill, onBack, Modifier.offset(y = 10.dp)) {
            Icon(painterResource(R.drawable.fast_forward), null, tint = Color.White, modifier = Modifier.size(24.dp).rotate(180f))
        }
        DiscButton(72.dp, accent, onToggle) {
            Icon(painterResource(if (playing) R.drawable.pause else R.drawable.play), null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        DiscButton(56.dp, DiscButtonFill, onNext, Modifier.offset(y = 10.dp)) {
            Icon(painterResource(R.drawable.fast_forward), null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun LikeButton(liked: Boolean, onClick: () -> Unit) {
    DiscButton(40.dp, DiscButtonFill, onClick) {
        Icon(
            painterResource(if (liked) R.drawable.favorite else R.drawable.favorite_border),
            null,
            tint = Color.White.copy(alpha = if (liked) 1f else 0.8f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DiscButton(
    size: Dp,
    fill: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(fill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// a circle with a line through it
@Composable
private fun BlockGlyph(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val stroke = 2.dp.toPx()
        drawCircle(color, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        val inset = size.minDimension * 0.22f
        drawLine(color, Offset(inset, inset), Offset(size.width - inset, size.height - inset), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

// the cover as a disc with the seek ring on it: from the left going clockwise over the top, with a white dot at the playhead that can be dragged round
@Composable
private fun DiscCover(url: String?, position: LivePosition, duration: Long, live: Boolean, modifier: Modifier) {
    val connection = LocalPlayerConnection.current
    var scrub by remember { mutableStateOf<Float?>(null) }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .pointerInput(live, duration) {
                if (!live) return@pointerInput
                detectDragGestures(
                    onDragStart = { scrub = ringFraction(it, size) },
                    onDrag = { change, _ -> scrub = ringFraction(change.position, size) },
                    onDragEnd = {
                        scrub?.let { connection?.seekTo((it * duration).toLong().coerceIn(0L, duration)) }
                        scrub = null
                    },
                    onDragCancel = { scrub = null },
                )
            },
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(Modifier.fillMaxSize()) {
            // read here, in the draw, so the dot moves on every frame without recomposing the player
            val fraction = scrub ?: if (live) (position.positionMs().toFloat() / duration).coerceIn(0f, 1f) else 0.5f
            val radius = size.minDimension / 2f * 0.915f
            val centre = center
            val stroke = 2.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.14f), radius, centre, style = Stroke(stroke))
            drawArc(
                color = Color.White.copy(alpha = 0.92f),
                startAngle = 180f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(centre.x - radius, centre.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            val angle = Math.toRadians((180f + 360f * fraction).toDouble())
            val dot = Offset(centre.x + radius * cos(angle).toFloat(), centre.y + radius * sin(angle).toFloat())
            drawCircle(Color.Black.copy(alpha = 0.28f), 11.dp.toPx(), dot + Offset(0f, 1.5.dp.toPx()))
            drawCircle(Color.White, 9.dp.toPx(), dot)
        }
    }
}

// how far round the ring a touch is: 0 at the left, going clockwise over the top, back to 1 at the left again
private fun ringFraction(point: Offset, size: IntSize): Float {
    val dx = point.x - size.width / 2f
    val dy = point.y - size.height / 2f
    val degrees = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
    return (((degrees - 180f) % 360f) + 360f) % 360f / 360f
}
