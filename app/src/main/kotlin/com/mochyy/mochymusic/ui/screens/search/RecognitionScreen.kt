// RecognitionScreen.kt

package com.mochyy.mochymusic.ui.screens.search

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.db.entities.RecognitionHistory
import com.mochyy.mochymusic.recognition.MusicRecognitionService
import com.mochyy.mochymusic.ui.theme.CircleShape
import com.mochyy.mochymusic.ui.utils.stableSystemBars
import com.music.shazamkit.models.RecognitionResult
import com.music.shazamkit.models.RecognitionStatus

/** Listens for about ten seconds, asks Shazam what is playing and shows the song with a way to search for it in the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecognitionScreen(navController: NavController) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val status by MusicRecognitionService.recognitionStatus.collectAsState()

    var hasPermission by remember { mutableStateOf(MusicRecognitionService.hasRecordPermission(context)) }
    // bumping this starts a new listen, it begins at 1 so the first one runs as soon as the screen opens with the microphone allowed
    var attempt by remember { mutableIntStateOf(if (hasPermission) 1 else 0) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (granted) attempt += 1
    }

    // the service keeps its last result in a shared flow, so a result from an earlier visit must not show up first
    LaunchedEffect(attempt) {
        if (attempt == 0 || !hasPermission) return@LaunchedEffect
        MusicRecognitionService.reset()
        val outcome = MusicRecognitionService.recognize(context.applicationContext)
        if (outcome is RecognitionStatus.Success) {
            val r = outcome.result
            database.query {
                insert(
                    RecognitionHistory(
                        trackId = r.trackId,
                        title = r.title,
                        artist = r.artist,
                        album = r.album,
                        coverArtUrl = r.coverArtUrl,
                        coverArtHqUrl = r.coverArtHqUrl,
                        genre = r.genre,
                        releaseDate = r.releaseDate,
                        label = r.label,
                        shazamUrl = r.shazamUrl,
                        appleMusicUrl = r.appleMusicUrl,
                        spotifyUrl = r.spotifyUrl,
                        isrc = r.isrc,
                        youtubeVideoId = r.youtubeVideoId,
                    ),
                )
            }
        }
    }

    // leaving the screen ends the listen: the recording loop stops when its coroutine is cancelled
    DisposableEffect(Unit) {
        onDispose { MusicRecognitionService.reset() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = WindowInsets.stableSystemBars.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding())
                .padding(horizontal = 4.dp, vertical = 8.dp),
        ) {
            IconButton(onClick = { navController.navigateUp() }) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back),
                    contentDescription = stringResource(R.string.back_button_desc),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.recognition_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !hasPermission -> MessageBlock(
                    title = stringResource(R.string.recognition_need_mic),
                    hint = null,
                    action = stringResource(R.string.recognition_allow_mic),
                    onAction = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )

                status is RecognitionStatus.Listening -> ListeningBlock(
                    title = stringResource(R.string.recognition_listening),
                    hint = stringResource(R.string.recognition_listening_hint),
                    pulsing = true,
                )

                status is RecognitionStatus.Processing -> ListeningBlock(
                    title = stringResource(R.string.recognition_processing),
                    hint = null,
                    pulsing = false,
                )

                status is RecognitionStatus.Success -> ResultBlock(
                    result = (status as RecognitionStatus.Success).result,
                    onSearch = { r ->
                        navController.navigate(searchRoute("${r.title} ${r.artist}"))
                    },
                    onRetry = { attempt += 1 },
                )

                status is RecognitionStatus.NoMatch -> MessageBlock(
                    title = stringResource(R.string.recognition_no_match),
                    hint = stringResource(R.string.recognition_no_match_hint),
                    action = stringResource(R.string.recognition_try_again),
                    onAction = { attempt += 1 },
                )

                status is RecognitionStatus.Error -> MessageBlock(
                    title = stringResource(R.string.recognition_failed),
                    hint = (status as RecognitionStatus.Error).message,
                    action = stringResource(R.string.recognition_try_again),
                    onAction = { attempt += 1 },
                )

                // the moment between opening the screen and the listen starting
                else -> ListeningBlock(
                    title = stringResource(R.string.recognition_tap_to_start),
                    hint = null,
                    pulsing = false,
                    onClick = { attempt += 1 },
                )
            }
        }
    }
}

@Composable
private fun ListeningBlock(
    title: String,
    hint: String?,
    pulsing: Boolean,
    onClick: (() -> Unit)? = null,
) {
    val transition = rememberInfiniteTransition(label = "recognitionPulse")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Restart),
        label = "wave",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
            if (pulsing) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .scale(1f + wave * 0.65f)
                        .alpha(1f - wave)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                )
            }
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.mic),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(52.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        if (hint != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MessageBlock(
    title: String,
    hint: String?,
    action: String,
    onAction: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        if (hint != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun ResultBlock(
    result: RecognitionResult,
    onSearch: (RecognitionResult) -> Unit,
    onRetry: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val cover = result.coverArtHqUrl ?: result.coverArtUrl
        Box(
            modifier = Modifier
                .size(240.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.music_note),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(64.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = result.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = result.artist,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        result.album?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = { onSearch(result) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.recognition_search_in_app))
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.recognition_try_again))
        }
    }
}
