package pl.cashshare.ui.components

import androidx.compose.animation.core.animateFloat
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.cashshare.R
import pl.cashshare.data.Money
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

private val avatarPalette = listOf(
    Color(0xFFB4E5C8), Color(0xFFFFD8A8), Color(0xFFC7D7FE), Color(0xFFF8C4D4),
    Color(0xFFD6CCFF), Color(0xFFBDE7F0), Color(0xFFFFE89C), Color(0xFFE2D3C2),
)

@Composable
fun Avatar(name: String, avatarPath: String?, size: Dp = 48.dp, cookie: Boolean = false) {
    val shape = if (cookie) MaterialShapes.Cookie9Sided.toShape() else MaterialShapes.Circle.toShape()
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, avatarPath) {
        value = avatarPath?.let { path ->
            withContext(Dispatchers.IO) {
                runCatching {
                    if (File(path).exists()) BitmapFactory.decodeFile(path)?.asImageBitmap() else null
                }.getOrNull()
            }
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(shape),
        )
    } else {
        val color = avatarPalette[abs(name.hashCode()) % avatarPalette.size]
        Box(
            modifier = Modifier.size(size).clip(shape).background(color),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials(name),
                color = Color(0xFF1C1B1F),
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).sp,
            )
        }
    }
}

/** Overlapping avatars for a group of people (max 3 shown, then "+N"). */
@Composable
fun AvatarStack(people: List<pl.cashshare.data.Person>, size: Dp = 40.dp) {
    val shown = people.take(3)
    val extra = people.size - shown.size
    Box {
        shown.forEachIndexed { i, p ->
            Box(Modifier.padding(start = (size.value * 0.55f * i).dp)) {
                Box(
                    Modifier.size(size + 4.dp).clip(MaterialShapes.Circle.toShape())
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center,
                ) { Avatar(p.name, p.avatarPath, size = size) }
            }
        }
        if (extra > 0) {
            Box(Modifier.padding(start = (size.value * 0.55f * shown.size).dp)) {
                Box(
                    Modifier.size(size + 4.dp).clip(MaterialShapes.Circle.toShape())
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) { Text("+$extra", style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

@Composable
fun DebtProgress(progress: Float, modifier: Modifier = Modifier, thick: Boolean = false) {
    // Fills up from empty with a soft spring the first time it appears, then follows changes.
    val anim = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        anim.animateTo(progress, androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 60f))
    }
    LinearWavyProgressIndicator(
        progress = { anim.value.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(if (thick) 14.dp else 10.dp),
        stopSize = 0.dp,
    )
}

/** A simple confetti burst drawn on a canvas. Plays when [trigger] changes to a positive value. */
@Composable
fun Confetti(trigger: Int, modifier: Modifier = Modifier) {
    if (trigger <= 0) return
    val colors = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary, Color(0xFFFFC107), Color(0xFFE91E63), Color(0xFF03A9F4),
    )
    val particles = remember(trigger) {
        List(140) {
            Particle(
                x = Random.nextFloat(),
                delay = Random.nextFloat() * 0.3f,
                speed = 0.6f + Random.nextFloat() * 0.8f,
                drift = (Random.nextFloat() - 0.5f) * 0.4f,
                size = 6f + Random.nextFloat() * 10f,
                rotation = Random.nextFloat() * 360f,
                spin = (Random.nextFloat() - 0.5f) * 720f,
                color = colors[Random.nextInt(colors.size)],
            )
        }
    }
    val anim = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(durationMillis = 2800, easing = LinearEasing))
    }
    if (anim.value >= 1f) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = anim.value
        particles.forEach { p ->
            val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            val y = -0.05f + local * p.speed * 1.2f
            val x = p.x + p.drift * local + kotlin.math.sin(local * 12f + p.x * 10f) * 0.02f
            val px = x * size.width
            val py = y * size.height
            rotate(p.rotation + p.spin * local, pivot = Offset(px, py)) {
                drawRect(
                    color = p.color.copy(alpha = 1f - local * 0.6f),
                    topLeft = Offset(px - p.size / 2, py - p.size / 4),
                    size = Size(p.size, p.size / 2),
                )
            }
        }
    }
}

private data class Particle(
    val x: Float, val delay: Float, val speed: Float, val drift: Float,
    val size: Float, val rotation: Float, val spin: Float, val color: Color,
)

@Composable
fun SearchListDialog(
    title: String,
    items: List<Pair<String, String>>,
    selected: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, items) {
        val q = query.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) items else items.filter { (k, label) ->
            k.lowercase().contains(q) || label.lowercase(Locale.getDefault()).contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text(stringResource(R.string.search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(filtered, key = { it.first }) { (key, label) ->
                        ListItem(
                            headlineContent = { Text(label) },
                            trailingContent = if (key == selected) {
                                { Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary) }
                            } else null,
                            modifier = Modifier.clickable { onSelect(key) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

fun currencyItems(): List<Pair<String, String>> = Money.allCurrencies().map { c ->
    c.currencyCode to "${c.currencyCode} · ${c.getDisplayName(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }} (${c.getSymbol(Locale.getDefault())})"
}

fun flagEmoji(countryCode: String): String {
    if (countryCode.length != 2) return ""
    val first = Character.codePointAt(countryCode.uppercase(), 0) - 0x41 + 0x1F1E6
    val second = Character.codePointAt(countryCode.uppercase(), 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

fun countryName(code: String): String =
    Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.getDefault()).ifEmpty { code }

fun countryItems(): List<Pair<String, String>> = Locale.getISOCountries()
    .filter { Money.currencyForCountry(it) != null }
    .map { it to "${flagEmoji(it)}  ${countryName(it)}" }
    .sortedBy { it.second.substringAfter("  ").lowercase(Locale.getDefault()) }

@Composable
fun DatePickerModal(initial: LocalDate?, onDismiss: () -> Unit, onPicked: (LocalDate?) -> Unit) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onPicked(state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() })
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val float = androidx.compose.animation.core.rememberInfiniteTransition(label = "empty")
        val dy by float.animateFloat(
            initialValue = -6f, targetValue = 6f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                tween(1800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "float",
        )
        val spin by float.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(tween(14000, easing = LinearEasing)),
            label = "spin",
        )
        Box(
            modifier = Modifier.size(96.dp)
                .graphicsLayer { translationY = dy * density; rotationZ = spin }
                .clip(MaterialShapes.Cookie7Sided.toShape())
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon, null,
                modifier = Modifier.size(44.dp).graphicsLayer { rotationZ = -spin },
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun LabeledValue(label: String, value: String, color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun RowSpaced(content: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) { content() }
}
