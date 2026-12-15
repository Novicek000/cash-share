package pl.cashshare.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import pl.cashshare.BuildConfigInfo
import pl.cashshare.R
import pl.cashshare.ui.theme.popIn
import pl.cashshare.ui.theme.pressBounce
import pl.cashshare.util.UpdateInfo
import pl.cashshare.util.UpdateStatus
import pl.cashshare.util.Updates

/** Full-screen "new version" page: what's new, update button, download progress and install. */
@Composable
fun UpdateScreen(info: UpdateInfo) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by Updates.status.collectAsStateWithLifecycle()
    val busy = status is UpdateStatus.Downloading || status is UpdateStatus.Installing ||
        status is UpdateStatus.NeedsConfirmation
    val notes = Updates.notesFor(info.notes)

    BackHandler(enabled = !busy) { Updates.closeScreen() }

    LaunchedEffect(status) {
        val st = status
        if (st is UpdateStatus.NeedsConfirmation) {
            Updates.setStatus(UpdateStatus.Installing)
            val ok = runCatching { context.startActivity(st.intent) }.isSuccess
            if (!ok) Updates.setStatus(UpdateStatus.Failed)
        }
    }

    val startUpdate: () -> Unit = {
        scope.launch(Dispatchers.Main.immediate) { Updates.downloadAndInstall(context, info) }
    }

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize().testTag("updateScreen")) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(40.dp))
                UpdateBadge(spinning = busy)
                Spacer(Modifier.height(28.dp))
                Text(
                    stringResource(R.string.update_available_title, info.version),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.popIn(1),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.update_current, BuildConfigInfo.versionName(context)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.popIn(2),
                )
                Spacer(Modifier.height(28.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().popIn(3),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.update_whats_new), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        val lines = notes.ifEmpty { listOf(stringResource(R.string.update_no_notes)) }
                        lines.forEachIndexed { i, line ->
                            Row(Modifier.popIn(4 + i)) {
                                Box(
                                    Modifier.padding(top = 7.dp).size(8.dp)
                                        .clip(MaterialShapes.Cookie4Sided.toShape())
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(line, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }

            AnimatedContent(
                targetState = status.kind(),
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), 0.94f))
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "updateStatus",
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            ) { kind ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (kind) {
                        Kind.IDLE, Kind.FAILED -> {
                            if (kind == Kind.FAILED) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                                    Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(R.string.update_failed),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            Button(
                                onClick = startUpdate,
                                modifier = Modifier.fillMaxWidth().height(56.dp).pressBounce().testTag("updateNow"),
                            ) {
                                Icon(Icons.Default.SystemUpdate, null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (kind == Kind.FAILED) R.string.update_retry else R.string.update_now))
                            }
                            TextButton(onClick = { Updates.closeScreen() }, modifier = Modifier.padding(top = 4.dp)) {
                                Text(stringResource(R.string.update_later))
                            }
                        }
                        Kind.DOWNLOADING -> {
                            val p = (status as? UpdateStatus.Downloading)?.progress
                            val shown by animateFloatAsState(p ?: 0f, spring(dampingRatio = 0.9f, stiffness = 120f), label = "dl")
                            Text(
                                if (p != null) stringResource(R.string.update_downloading, (p * 100).toInt())
                                else stringResource(R.string.downloading),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(Modifier.height(14.dp))
                            if (p != null) {
                                LinearWavyProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth().height(14.dp))
                            } else {
                                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth().height(14.dp))
                            }
                            Spacer(Modifier.height(44.dp))
                        }
                        Kind.INSTALLING -> {
                            Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(14.dp))
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth().height(14.dp))
                            Spacer(Modifier.height(44.dp))
                        }
                    }
                }
            }
        }
    }
}

private enum class Kind { IDLE, DOWNLOADING, INSTALLING, FAILED }

private fun UpdateStatus.kind(): Kind = when (this) {
    UpdateStatus.Idle -> Kind.IDLE
    is UpdateStatus.Downloading -> Kind.DOWNLOADING
    UpdateStatus.Installing, is UpdateStatus.NeedsConfirmation -> Kind.INSTALLING
    UpdateStatus.Failed -> Kind.FAILED
}

@Composable
private fun UpdateBadge(spinning: Boolean) {
    val t = rememberInfiniteTransition(label = "badge")
    val spin by t.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (spinning) 3000 else 14000, easing = LinearEasing)),
        label = "spin",
    )
    val float by t.animateFloat(
        initialValue = -6f, targetValue = 6f,
        animationSpec = infiniteRepeatable(tween(1800), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "float",
    )
    Box(
        modifier = Modifier.size(128.dp).popIn()
            .graphicsLayer { translationY = float * density; rotationZ = spin }
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.SystemUpdate, null,
            modifier = Modifier.size(56.dp).graphicsLayer { rotationZ = -spin },
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/** Slides the update page up over the app, with the app's spring motion. */
@Composable
fun UpdateOverlay() {
    val show by Updates.screen.collectAsStateWithLifecycle()
    val info by Updates.available.collectAsStateWithLifecycle()
    androidx.compose.animation.AnimatedVisibility(
        visible = show && info != null,
        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(220)),
        exit = slideOutVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) { it / 3 } + fadeOut(tween(180)),
    ) {
        info?.let { UpdateScreen(it) }
    }
}
