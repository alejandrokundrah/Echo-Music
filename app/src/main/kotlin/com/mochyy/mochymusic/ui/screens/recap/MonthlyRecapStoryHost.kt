// the month's story opened from the home card: the same recap the profile card reveals, without a page card underneath to grow out of

package com.mochyy.mochymusic.ui.screens.recap

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.ProfileCardNumberKey
import com.mochyy.mochymusic.constants.ProfileJoinedEpochDayKey
import com.mochyy.mochymusic.constants.ProfilePicUriKey
import com.mochyy.mochymusic.constants.UsernameKey
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.ui.screens.setup.onboarding.IdCardAspect
import com.mochyy.mochymusic.ui.utils.stableSystemBars
import com.mochyy.mochymusic.utils.rememberPreference
import java.time.LocalDate

/** The month's recap, loaded then opened edge to edge; [force] is the experimental switch that opens it before the month is ready. */
@Composable
fun MonthlyRecapStoryHost(force: Boolean = false, onClosed: () -> Unit) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val currentOnClosed by rememberUpdatedState(onClosed)
    val (username) = rememberPreference(UsernameKey, "")
    val (photoUri) = rememberPreference(ProfilePicUriKey, "")
    val (cardNumberPref) = rememberPreference(ProfileCardNumberKey, "")
    val (joinedEpochDay) = rememberPreference(ProfileJoinedEpochDayKey, -1L)
    val totalListeningMs by remember(database) { database.totalListeningTimeMs() }.collectAsState(initial = 0L)

    var loaded by remember { mutableStateOf<Pair<RecapAvailability.Ready, LocalDate>?>(null) }
    var unavailable by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(database, force) {
        when (val outcome = runCatching { RecapRepository.recapFor(database, LocalDate.now(), force = force) }.getOrNull()) {
            is RecapAvailability.Ready -> {
                val joined = if (joinedEpochDay >= 0L) {
                    LocalDate.ofEpochDay(joinedEpochDay)
                } else {
                    runCatching { RecapRepository.firstPlayDate(database) }.getOrNull() ?: LocalDate.now()
                }
                loaded = outcome to joined
            }

            is RecapAvailability.NotYet -> unavailable = outcome.comeBackText(context)
            null -> unavailable = context.getString(R.string.rw_empty_history)
        }
    }

    LaunchedEffect(unavailable) {
        val text = unavailable ?: return@LaunchedEffect
        TopToaster.show(text, iconRes = R.drawable.history)
        currentOnClosed()
    }

    val pair = loaded
    if (pair == null) {
        BackHandler(enabled = true) { currentOnClosed() }
        return
    }

    val (ready, joinedDate) = pair
    val cardNumber = cardNumberPref.ifBlank { "00000000000" }
    val photo: Any? = photoUri.takeIf { it.isNotBlank() }?.let { if (it.contains("://")) it else "file://$it" }
    val joinedText = stringResource(R.string.profile_joined_at, joinedDate.format(DateLong))
    val data = remember(ready, username, photo, cardNumber, joinedText, joinedDate, totalListeningMs) {
        RecapStoryData(
            stats = ready.stats,
            monthProgress = ready.monthProgressPercent,
            username = username,
            photo = photo,
            cardNumber = cardNumber,
            joinedText = joinedText,
            joinedDate = joinedDate,
            allTimeMs = totalListeningMs,
        )
    }

    // the story grows from a card laid where the profile's own card sits, so the phone pages read the same from home
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val topInset = WindowInsets.stableSystemBars.asPaddingValues().calculateTopPadding()
    val anchors = remember(windowInfo.containerSize, density, topInset) {
        val width = windowInfo.containerSize.width.toFloat()
        val top = with(density) { topInset.toPx() }
        val pad = with(density) { 20.dp.toPx() }
        val cardWidth = (width - pad * 2).coerceAtLeast(1f)
        val cardHeight = cardWidth / IdCardAspect
        RecapAnchors(
            expandedCard = Rect(Offset(pad, top + with(density) { 28.dp.toPx() }), Size(cardWidth, cardHeight)),
            headerCard = Rect(Offset(pad, top), Size(cardWidth, cardHeight)),
            headerHeight = top + cardHeight + with(density) { 49.dp.toPx() },
            topInset = top,
        )
    }

    val payload = remember(data) { recapBarcodePayload(data.stats.range) }
    val caption = recapBarcodeCaption(payload, cardNumber)

    RecapStoryHost(
        data = data,
        anchors = anchors,
        payload = payload,
        caption = caption,
        onCovered = {},
        onReturned = {},
        onClosed = currentOnClosed,
    )
}
