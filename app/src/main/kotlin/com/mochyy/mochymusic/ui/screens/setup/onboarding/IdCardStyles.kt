// the three looks of the id card people can pick from: orbit, vinyl and soundwave

package com.mochyy.mochymusic.ui.screens.setup.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.IdCardStyleKey
import com.mochyy.mochymusic.utils.rememberEnumPreference
import kotlin.math.abs
import kotlin.math.sin

enum class IdCardStyle { Orbit, Vinyl, Soundwave }

/** the design picked on the profile page */
@Composable
internal fun rememberIdCardStyle(): IdCardStyle {
    val style by rememberEnumPreference(IdCardStyleKey, IdCardStyle.Orbit)
    return style
}

/** the colour of the main text on a design, for copies that take off from the card */
internal val IdCardStyle.ink: Color
    get() = if (this == IdCardStyle.Soundwave) Color(0xFF141414) else Color.White

/** the photo's outline [t] of the way from the card (0) to a round avatar (1) */
internal fun idCardPhotoShape(style: IdCardStyle, t: Float): Shape =
    if (style == IdCardStyle.Soundwave) {
        RoundedCornerShape(percent = (13 + 37 * t.coerceIn(0f, 1f)).toInt())
    } else {
        RoundedCornerShape(percent = 50)
    }

/** where things sit on a design, in the card's 332 x 176 units */
private class IdCardSpots(
    val photoX: Float,
    val photoY: Float,
    val photoSize: Float,
    val textX: Float,
    val textWidth: Float,
    val nameY: Float,
    val numberX: Float,
    val numberY: Float,
)

private fun spotsOf(style: IdCardStyle) = when (style) {
    IdCardStyle.Orbit -> IdCardSpots(23f, 49f, 80f, 124f, 192f, 80f, 22f, 18f)
    IdCardStyle.Vinyl -> IdCardSpots(20f, 48f, 80f, 114f, 164f, 66f, 20f, 146f)
    // the name block starts higher and the number sits lower so tall scripts (thai, arabic) do not run into it; the waveform starts at about y 133
    IdCardStyle.Soundwave -> IdCardSpots(16f, 16f, 104f, 136f, 180f, 36f, 136f, 112f)
}

/** the card's background and decoration */
internal fun DrawScope.drawIdCardArt(style: IdCardStyle) {
    val u = size.width / 332f
    when (style) {
        IdCardStyle.Orbit -> {
            drawRect(
                Brush.radialGradient(
                    0f to Color(0xFF4B2BB5),
                    0.42f to Color(0xFF1A1446),
                    1f to Color(0xFF0C0B1C),
                    center = Offset(size.width, 0f),
                    radius = size.width * 1.2f,
                ),
            )
            rotate(-20f, pivot = Offset(292f * u, 85f * u)) {
                drawOval(Color(0x4796DCFF), topLeft = Offset(102f * u, 20f * u), size = Size(380f * u, 130f * u), style = Stroke(u))
            }
        }
        IdCardStyle.Vinyl -> {
            drawRect(Color(0xFF121212))
            val center = Offset(329f * u, 88f * u)
            drawCircle(Color(0xFF1D1D1F), radius = 115f * u, center = center)
            for (i in 0 until 16) drawCircle(Color(0xFF2B2B2E), radius = (112f - i * 4.5f) * u, center = center, style = Stroke(u))
            drawCircle(Color(0xFFFF5A3C), radius = 38f * u, center = center)
            drawCircle(Color(0xFF121212), radius = 5f * u, center = center)
        }
        IdCardStyle.Soundwave -> {
            drawRect(Color(0xFFF2EFE8))
            val step = 300f / 46f
            for (i in 0 until 46) {
                val h = 7f + abs(sin(i * 0.55f)) * 17f + (i * 7 % 5)
                drawRoundRect(
                    Color(0xFF141414),
                    topLeft = Offset((16f + i * step) * u, (148f - h / 2f) * u),
                    size = Size((step - 2.5f) * u, h * u),
                    cornerRadius = CornerRadius(2f * u),
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.StyledIdCardContent(
    style: IdCardStyle,
    unit: Dp,
    name: String,
    photo: Any?,
    cardNumber: String,
    joinedText: String,
    onPhotoClick: (() -> Unit)?,
    anchors: IdCardAnchors?,
    partsAlpha: () -> Float,
    photoAlpha: () -> Float,
    nameAlpha: () -> Float,
    showEditHint: Boolean,
) {
    val spots = spotsOf(style)
    val light = style == IdCardStyle.Soundwave
    val ink = style.ink
    val muted = when (style) {
        IdCardStyle.Orbit -> Color(0xFFB9B4E8)
        IdCardStyle.Vinyl -> Color(0xFF9A9A9F)
        IdCardStyle.Soundwave -> Color(0xFF6B665E)
    }
    val photoShape = idCardPhotoShape(style, 0f)

    // the echo mark, top left with the wordmark on vinyl and top right on the others
    Icon(
        painter = painterResource(R.drawable.ic_mochy_mark),
        contentDescription = null,
        tint = ink,
        modifier = Modifier
            .offset(x = unit * if (style == IdCardStyle.Vinyl) 20f else 282f, y = unit * 10f)
            .size(unit * 34f),
    )
    if (style == IdCardStyle.Vinyl) {
        Text(
            text = "ECHO",
            color = ink,
            fontSize = (unit.value * 13f).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (unit.value * 3f).sp,
            modifier = Modifier.offset(x = unit * 60f, y = unit * 18f),
        )
    }

    if (style == IdCardStyle.Orbit) {
        Box(
            Modifier
                .offset(x = unit * (spots.photoX - 3f), y = unit * (spots.photoY - 3f))
                .size(unit * (spots.photoSize + 6f))
                .border(
                    unit * 2.5f,
                    Brush.sweepGradient(listOf(Color(0xFF6EE7FF), Color(0xFFA78BFA), Color(0xFFF472B6), Color(0xFF6EE7FF))),
                    RoundedCornerShape(percent = 50),
                ),
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset(x = unit * spots.photoX, y = unit * spots.photoY)
            .size(unit * spots.photoSize)
            .flyingPart(anchors, photoAlpha) { this.photo = it }
            .clip(photoShape)
            .background(if (light) Color(0xFFD8D3C8) else Color(0xFF2C2A3A))
            .then(if (onPhotoClick != null) Modifier.clickable(onClick = onPhotoClick) else Modifier),
    ) {
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = stringResource(R.string.onb_profile_picture),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (onPhotoClick != null) {
            Icon(
                painterResource(R.drawable.add),
                contentDescription = stringResource(R.string.onb_add_profile_picture),
                tint = ink.copy(alpha = 0.7f),
                modifier = Modifier.size(unit * 34f),
            )
        }
    }

    Column(
        Modifier
            .offset(x = unit * spots.textX, y = unit * spots.nameY)
            .width(unit * spots.textWidth),
    ) {
        if (style != IdCardStyle.Vinyl) {
            Text(
                text = stringResource(if (light) R.string.id_card_member else R.string.id_card_listener),
                color = if (light) muted else Color(0xFF9FE8FF),
                fontFamily = FontFamily.Monospace,
                fontSize = (unit.value * 9f).sp,
                maxLines = 1,
                modifier = Modifier.padding(bottom = unit * 2f),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            var nameCut by remember { mutableStateOf(false) }
            Text(
                text = name,
                color = ink,
                fontSize = (unit.value * 18f).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = {
                    anchors?.nameLayout = it
                    nameCut = it.hasVisualOverflow
                },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .flyingPart(anchors, nameAlpha) { this.name = it },
            )
            if (showEditHint && !nameCut) EditHint(ink.copy(alpha = 0.7f), unit * 12f, nameAlpha)
        }
        Text(
            text = joinedText,
            color = ink.copy(alpha = 0.75f),
            fontSize = (unit.value * 10f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.offset(x = unit * spots.numberX, y = unit * spots.numberY),
    ) {
        Text(
            text = stringResource(R.string.onb_card_profile_usr, cardNumber),
            color = muted,
            fontFamily = FontFamily.Monospace,
            fontSize = (unit.value * 10f).sp,
            maxLines = 1,
            onTextLayout = { anchors?.numberLayout = it },
            modifier = Modifier.flyingPart(anchors, partsAlpha) { number = it },
        )
        if (showEditHint) EditHint(muted, unit * 10f, partsAlpha)
    }
}
