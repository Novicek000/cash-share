package pl.cashshare.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset

/** Shared motion for the whole app: springy, expressive and consistent. */
object Motion {
    private val slideSpring = spring<IntOffset>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    private val scaleSpring = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)

    val enter: EnterTransition = slideInHorizontally(slideSpring) { it / 3 } + fadeIn(tween(220)) + scaleIn(scaleSpring, 0.94f)
    val exit: ExitTransition = slideOutHorizontally(slideSpring) { -it / 8 } + fadeOut(tween(180))
    val popEnter: EnterTransition = slideInHorizontally(slideSpring) { -it / 8 } + fadeIn(tween(220))
    val popExit: ExitTransition = slideOutHorizontally(slideSpring) { it / 3 } + fadeOut(tween(180)) + scaleOut(scaleSpring, 0.94f)

    val tabEnter: EnterTransition = fadeIn(tween(240, delayMillis = 60)) + scaleIn(scaleSpring, 0.96f)
    val tabExit: ExitTransition = fadeOut(tween(120))
}

/** Gently shrinks while pressed and springs back when released. Does not consume touches. */
fun Modifier.pressBounce(pressedScale: Float = 0.96f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                waitForUpOrCancellation()
                pressed = false
            }
        }
}

/** Pops in (scale + fade) the first time it is shown. [index] staggers items of a list. */
fun Modifier.popIn(index: Int = 0): Modifier = composed {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index.coerceAtMost(8) * 40).toLong())
        anim.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
    }
    graphicsLayer {
        val v = anim.value
        alpha = v.coerceIn(0f, 1f)
        scaleX = 0.9f + 0.1f * v
        scaleY = 0.9f + 0.1f * v
        translationY = (1f - v) * 24f * density
    }
}

/** Smoothly counts a money amount (minor units) from its previous value to [target]. */
@Composable
fun animatedAmount(target: Long): Long {
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(0L) }
    val fraction = remember { Animatable(1f) }
    LaunchedEffect(target) {
        from += ((to - from) * fraction.value).toLong()
        to = target
        fraction.snapTo(0f)
        fraction.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }
    return from + ((to - from) * fraction.value).toLong()
}

/** [animatedAmount] for every currency of a total. */
@Composable
fun animatedTotals(totals: Map<String, Long>): Map<String, Long> {
    val result = LinkedHashMap<String, Long>()
    for ((currency, value) in totals) {
        androidx.compose.runtime.key(currency) { result[currency] = animatedAmount(value) }
    }
    return result
}
