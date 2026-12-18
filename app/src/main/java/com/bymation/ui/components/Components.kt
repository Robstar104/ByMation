package com.bymation.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bymation.ui.glass.glass
import com.bymation.ui.glass.liquidGlass
import com.bymation.ui.glass.pressEffect
import com.bymation.ui.glass.rememberPressScale
import com.bymation.ui.glass.tileSheen
import com.bymation.ui.theme.ByTheme
import com.bymation.ui.theme.ByType
import com.bymation.ui.theme.tileBrush
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle

// ---------------------------------------------------------------------------
// Überschriften
// ---------------------------------------------------------------------------

@Composable
fun LargeTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ByType.largeTitle, color = ByTheme.colors.text)
            if (subtitle != null) {
                Text(subtitle, style = ByType.subhead, color = ByTheme.colors.textSecondary)
            }
        }
        trailing?.invoke(this)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = ByType.caption,
        color = ByTheme.colors.textSecondary,
        modifier = modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp),
    )
}

// ---------------------------------------------------------------------------
// Karten & Zeilen
// ---------------------------------------------------------------------------

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedRectangle(cornerRadius)
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, if (onClick != null) 0.975f else 1f)
    Column(
        modifier
            .glass(shape, layerBlock = { scaleX = scale.value; scaleY = scale.value })
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun IconBadge(
    icon: ImageVector,
    color: Int,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = size * 0.3f,
) {
    val shape = RoundedRectangle(cornerRadius)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(tileBrush(color))
            .tileSheen(shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Int = 0,
    titleColor: Color = ByTheme.colors.text,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clip(RoundedRectangle(14.dp)).clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBadge(icon, iconColor, size = 32.dp)
            Spacer(Modifier.width(12.dp))
        } else if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = ByType.body, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = ByType.footnote, color = ByTheme.colors.textSecondary)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun Separator(modifier: Modifier = Modifier, inset: Dp = 0.dp) {
    Box(
        modifier
            .padding(start = inset)
            .fillMaxWidth()
            .height(0.7.dp)
            .background(ByTheme.colors.separator),
    )
}

// ---------------------------------------------------------------------------
// Knöpfe
// ---------------------------------------------------------------------------

/** Runder Liquid-Glass-Knopf für schwebende Bedienelemente. */
@Composable
fun LiquidIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    accent: Boolean = false,
) {
    val colors = ByTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, 1.12f)
    val pressed by interaction.collectIsPressedAsState()
    val glow by animateFloatAsState(if (pressed) 1f else 0f, label = "glow")
    val tint = if (accent) colors.accent.copy(alpha = 0.78f) else colors.chromeTint
    Box(
        modifier
            .size(size)
            .liquidGlass(
                shape = Capsule(),
                tint = tint,
                refractionHeight = size * 0.24f,
                refractionAmount = size * 0.45f,
                layerBlock = { scaleX = scale.value; scaleY = scale.value },
                onDrawFront = { drawRect(Color.White.copy(alpha = 0.12f * glow)) },
            )
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (accent) colors.onAccent else colors.text,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

/** Kapselförmiger Liquid-Glass-Knopf mit Text. */
@Composable
fun LiquidPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Boolean = false,
    height: Dp = 46.dp,
) {
    val colors = ByTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, 1.06f)
    val tint = if (accent) colors.accent.copy(alpha = 0.80f) else colors.chromeTint
    val content = if (accent) colors.onAccent else colors.text
    Row(
        modifier
            .height(height)
            .liquidGlass(
                shape = Capsule(),
                tint = tint,
                refractionHeight = 12.dp,
                refractionAmount = 22.dp,
                layerBlock = { scaleX = scale.value; scaleY = scale.value },
            )
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = ByType.headline.copy(fontSize = ByType.callout.fontSize), color = content)
    }
}

/** Hauptaktion im Inhalt: farbige Kapsel mit Glanz. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = ByTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = Capsule()
    Row(
        modifier
            .heightIn(min = 52.dp)
            .pressEffect(interaction, 0.96f)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .shadow(14.dp, shape, ambientColor = colors.accent, spotColor = colors.accent)
            .clip(shape)
            .background(Brush.linearGradient(colors.accentGradient))
            .tileSheen(shape)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = ByType.headline, color = colors.onAccent)
    }
}

/** Zweitrangige Aktion: Glas-Kapsel mit farbigem Text. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = ByTheme.colors.accent,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interaction, 0.96f)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .glass(Capsule(), shadowElevation = 10.dp, layerBlock = { scaleX = scale.value; scaleY = scale.value })
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = ByType.headline.copy(fontSize = ByType.callout.fontSize), color = color)
    }
}

/** Dezenter Textknopf. */
@Composable
fun TextButtonSmall(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = ByTheme.colors.accent) {
    Text(
        text,
        style = ByType.callout.copy(fontWeight = FontWeight.SemiBold),
        color = color,
        modifier = modifier
            .clip(Capsule())
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** Kleiner runder Knopf innerhalb von Karten. */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    tint: Color = ByTheme.colors.textSecondary,
    background: Color = ByTheme.colors.fieldFill,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick, role = Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

// ---------------------------------------------------------------------------
// Schalter, Segmente, Chips
// ---------------------------------------------------------------------------

/** Flüssiger Schalter: der Knopf dehnt sich beim Drücken und federt hinüber. */
@Composable
fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = ByTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val progress by animateFloatAsState(
        if (checked) 1f else 0f,
        spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "switch",
    )
    val stretch by animateDpAsState(if (pressed) 8.dp else 0.dp, spring(stiffness = Spring.StiffnessMedium), label = "stretch")
    val trackWidth = 52.dp
    val thumbWidth = 28.dp + stretch
    val track = lerp(colors.switchOff, colors.switchOn, progress)
    Box(
        modifier
            .size(trackWidth, 32.dp)
            .clip(Capsule())
            .background(track)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            Modifier
                .padding(2.dp)
                .offset { IntOffset(((trackWidth - 4.dp - thumbWidth) * progress).roundToPx(), 0) }
                .size(thumbWidth, 28.dp)
                .shadow(3.dp, Capsule())
                .background(Color.White, Capsule()),
        )
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ByTheme.colors
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(Capsule())
            .background(colors.fieldFill),
    ) {
        val segment = maxWidth / options.size
        val offset by animateDpAsState(
            segment * selected,
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
            label = "segment",
        )
        Box(
            Modifier
                .offset { IntOffset(offset.roundToPx(), 0) }
                .width(segment)
                .fillMaxHeight()
                .padding(3.dp)
                .shadow(if (colors.isDark) 0.dp else 3.dp, Capsule())
                .background(if (colors.isDark) Color.White.copy(alpha = 0.2f) else Color.White, Capsule()),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEachIndexed { index, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = ByType.subhead.copy(
                            fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (index == selected) colors.text else colors.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val colors = ByTheme.colors
    val background by animateColorAsState(if (selected) colors.accent else colors.fieldFill, label = "chip")
    val content = if (selected) colors.onAccent else colors.text
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressEffect(interaction, 0.94f)
            .clip(Capsule())
            .background(background)
            .clickable(interaction, indication = null, role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = ByType.subhead.copy(fontWeight = FontWeight.Medium), color = content, maxLines = 1)
    }
}

@Composable
fun Stepper(
    label: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ByTheme.colors
    Row(
        modifier.clip(Capsule()).background(colors.fieldFill).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(Icons.Rounded.Remove, "Weniger", onDecrement, background = Color.Transparent, tint = colors.text)
        Text(
            label,
            style = ByType.subhead.copy(fontWeight = FontWeight.SemiBold),
            color = colors.text,
            modifier = Modifier.widthIn(min = 64.dp).padding(horizontal = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        CircleIconButton(Icons.Rounded.Add, "Mehr", onIncrement, background = Color.Transparent, tint = colors.text)
    }
}

// ---------------------------------------------------------------------------
// Textfelder
// ---------------------------------------------------------------------------

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    textStyle: TextStyle = ByType.body,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    LaunchedEffect(value) {
        if (value != field.text) field = TextFieldValue(value, TextRange(value.length))
    }
    GlassTextFieldValue(
        value = field,
        onValueChange = {
            field = it
            if (it.text != value) onValueChange(it.text)
        },
        modifier = modifier,
        placeholder = placeholder,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = textStyle,
        keyboardType = keyboardType,
        imeAction = imeAction,
        onImeAction = onImeAction,
        trailing = trailing,
    )
}

@Composable
fun GlassTextFieldValue(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    textStyle: TextStyle = ByType.body,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = ByTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = textStyle.copy(color = colors.text),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (singleLine) imeAction else ImeAction.Default),
        keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedRectangle(16.dp))
                    .background(colors.fieldFill)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.text.isEmpty()) {
                        Text(placeholder, style = textStyle, color = colors.textTertiary)
                    }
                    inner()
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
        },
    )
}

/** Eingabe mehrerer Begriffe als Chips (z. B. Schlüsselwörter oder Kontakte). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagInput(
    tags: List<String>,
    onTagsChange: (List<String>) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colors = ByTheme.colors
    var input by remember { mutableStateOf("") }
    fun commit() {
        val parts = input.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isNotEmpty()) onTagsChange((tags + parts).distinct())
        input = ""
    }
    Column(modifier) {
        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                tags.forEach { tag ->
                    Row(
                        Modifier
                            .clip(Capsule())
                            .background(colors.accent.copy(alpha = if (colors.isDark) 0.28f else 0.14f))
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tag, style = ByType.subhead.copy(fontWeight = FontWeight.Medium), color = colors.text)
                        Spacer(Modifier.width(4.dp))
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { onTagsChange(tags - tag) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, "Entfernen", tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
        GlassTextField(
            value = input,
            onValueChange = { text ->
                if (text.endsWith(",")) {
                    input = text
                    commit()
                } else {
                    input = text
                }
            },
            placeholder = placeholder,
            keyboardType = keyboardType,
            onImeAction = ::commit,
            trailing = {
                if (input.isNotBlank()) {
                    CircleIconButton(
                        Icons.Rounded.Add,
                        "Hinzufügen",
                        ::commit,
                        size = 28.dp,
                        tint = colors.onAccent,
                        background = colors.accent,
                    )
                }
            },
        )
    }
}

// ---------------------------------------------------------------------------
// Leere Zustände
// ---------------------------------------------------------------------------

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    color: Int = 0,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, color, size = 84.dp, cornerRadius = 28.dp)
        Spacer(Modifier.height(18.dp))
        Text(title, style = ByType.title3, color = ByTheme.colors.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            text,
            style = ByType.callout,
            color = ByTheme.colors.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/** Kleines farbiges Status-Etikett. */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = ByType.footnote.copy(fontWeight = FontWeight.SemiBold),
        color = color,
        modifier = modifier
            .clip(Capsule())
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
