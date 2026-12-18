package com.bymation.ui.glass

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bymation.ui.theme.ByTheme
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.cos
import kotlin.math.sin

/** Nur der bewegte Hintergrund – Quelle für Inhaltskarten. */
val LocalBackgroundBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Hintergrund + Inhalt – Quelle für schwebende Bedienelemente (Tab-Leiste, Knöpfe, Sheets). */
val LocalScreenBackdrop = staticCompositionLocalOf<Backdrop?> { null }

val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Milchglas für Inhaltskarten: unscharfer, farbverstärkter Hintergrund,
 * zarte Glanzkante und weicher Schatten.
 */
@Composable
fun Modifier.glass(
    shape: Shape,
    tint: Color = ByTheme.colors.glassTint,
    blur: Dp = 28.dp,
    shadowElevation: Dp = 18.dp,
    backdrop: Backdrop? = LocalBackgroundBackdrop.current,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier {
    val colors = ByTheme.colors
    val surface = if (supportsBlur) tint else colors.glassFallback
    if (backdrop == null) {
        return this
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .shadow(shadowElevation / 2, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(shape)
            .background(surface)
            .border(0.8.dp, colors.stroke, shape)
    }
    val highlightAlpha = if (colors.isDark) 0.55f else 0.9f
    val shadowColor = colors.shadow
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blur.toPx())
        },
        highlight = { Highlight.Default.copy(alpha = highlightAlpha) },
        shadow = { Shadow(radius = shadowElevation, color = shadowColor) },
        layerBlock = layerBlock,
        onDrawSurface = { drawRect(surface) },
    )
}

/**
 * Echtes "Liquid Glass" für schwebende Bedienelemente: der Inhalt dahinter wird an den
 * Rändern wie durch eine Glaslinse gebrochen (ab Android 13), unscharf und farbverstärkt.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = ByTheme.colors.chromeTint,
    blur: Dp = 6.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 28.dp,
    chromaticAberration: Boolean = true,
    shadowElevation: Dp = 22.dp,
    backdrop: Backdrop? = LocalScreenBackdrop.current,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    onDrawFront: (DrawScope.() -> Unit)? = null,
): Modifier {
    val colors = ByTheme.colors
    if (backdrop == null || !supportsBlur) {
        return this
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .shadow(shadowElevation / 2, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(shape)
            .background(colors.chromeFallback)
            .border(0.8.dp, colors.stroke, shape)
            .then(if (onDrawFront != null) Modifier.drawWithContent { drawContent(); onDrawFront() } else Modifier)
    }
    val shadowColor = colors.shadow
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blur.toPx())
            lens(
                refractionHeight = refractionHeight.toPx(),
                refractionAmount = refractionAmount.toPx(),
                depthEffect = true,
                chromaticAberration = chromaticAberration,
            )
        },
        highlight = { Highlight.Default },
        shadow = { Shadow(radius = shadowElevation, color = shadowColor) },
        layerBlock = layerBlock,
        onDrawSurface = { drawRect(tint) },
        onDrawFront = onDrawFront,
    )
}

/** Sanftes "Eindrücken" wie bei iOS – Glas gibt unter dem Finger leicht nach. */
@Composable
fun Modifier.pressEffect(interactionSource: InteractionSource, pressedScale: Float = 0.95f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Animierter Skalierungsfaktor für gedrückte Elemente (als Lambda für layerBlock nutzbar). */
@Composable
fun rememberPressScale(interactionSource: InteractionSource, pressedScale: Float): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    return animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
}

/** Glanz auf farbigen Kacheln: heller Lichtstreif oben links und feine Lichtkante. */
fun Modifier.tileSheen(shape: Shape): Modifier = this
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.30f),
                0.45f to Color.White.copy(alpha = 0.04f),
                1f to Color.Transparent,
                start = Offset.Zero,
                end = Offset(size.width * 0.7f, size.height),
            ),
        )
    }
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.22f)),
        ),
        shape = shape,
    )

/**
 * Bewegter Hintergrund aus weichen Farbwolken – darauf wirkt das Glas lebendig.
 * Die Animation liest nur in der Zeichenphase und löst keine Recomposition aus.
 */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier, animated: Boolean = true) {
    val colors = ByTheme.colors
    // Nur animieren, wenn gewünscht – spart Akku und hält Tests/Screenshots stabil.
    val phase: State<Float> = if (animated) {
        rememberInfiniteTransition(label = "background").animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(36_000, easing = LinearEasing)),
            label = "phase",
        )
    } else {
        remember { mutableFloatStateOf(0.6f) }
    }
    val anchors = listOf(
        Offset(0.08f, 0.10f),
        Offset(0.98f, 0.32f),
        Offset(0.12f, 0.72f),
        Offset(0.88f, 0.98f),
    )
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(colors.bgTop, colors.bgBottom)))
        val t = phase.value
        colors.blobs.forEachIndexed { i, color ->
            val anchor = anchors[i % anchors.size]
            val speed = 1f + i * 0.35f
            val center = Offset(
                x = size.width * (anchor.x + 0.14f * cos(t * speed + i)),
                y = size.height * (anchor.y + 0.07f * sin(t * speed * 0.8f + i * 1.7f)),
            )
            val radius = size.width * (0.78f + 0.10f * sin(t * 1.3f + i))
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color,
                    0.55f to color.copy(alpha = color.alpha * 0.45f),
                    1f to color.copy(alpha = 0f),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }
    }
}
