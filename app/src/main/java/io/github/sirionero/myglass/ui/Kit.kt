package io.github.sirionero.myglass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass

@Composable
fun Say(
    text: String,
    style: TextStyle = Type.Body,
    colour: Color = LocalTheme.current.ink,
    modifier: Modifier = Modifier,
    lines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
) = BasicText(
    text,
    modifier,
    style.copy(color = colour, textAlign = align ?: TextAlign.Unspecified),
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
)

/** Shrinks a little under the finger, like something that can be pushed. */
@Composable
fun Modifier.press(label: String? = null, role: Role = Role.Button, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(source, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

@Composable
fun RoundButton(glyph: Glyph, label: String, modifier: Modifier = Modifier, size: Dp = 44.dp, colour: Color? = null, onClick: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        modifier
            .press(onClick = onClick)
            .semantics { contentDescription = label }
            .size(size)
            .glass(Pane.Pill.copy(radius = size / 2)),
        Alignment.Center,
    ) { GlyphIcon(glyph, colour ?: theme.ink) }
}

/** A capsule: of glass, or filled with the accent for the one thing to do here. */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, glyph: Glyph? = null, main: Boolean = false, onClick: () -> Unit) {
    val theme = LocalTheme.current
    val ink = if (main) theme.onAccent else theme.ink
    Row(
        modifier
            .press(onClick = onClick)
            .height(44.dp)
            .glass(Pane.Pill.copy(radius = 22.dp, tint = theme.accent.takeIf { main }, cover = 0.94f.takeIf { main }))
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            GlyphIcon(glyph, ink, size = 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        Say(text, Type.Body.copy(fontWeight = FontWeight.SemiBold), ink, lines = 1)
    }
}

/** A choice among a few, on a card. */
@Composable
fun Chip(text: String, chosen: Boolean, modifier: Modifier = Modifier, glyph: Glyph? = null, onClick: () -> Unit) {
    val theme = LocalTheme.current
    val ink = if (chosen) theme.onAccent else theme.ink
    Row(
        modifier
            .press(onClick = onClick)
            .defaultMinSize(minHeight = 38.dp)
            .clip(CircleShape)
            .background(if (chosen) theme.accent else theme.ink.copy(alpha = 0.09f))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (glyph != null) {
            GlyphIcon(glyph, ink, size = 17.dp)
            Spacer(Modifier.width(6.dp))
        }
        Say(text, Type.Small.copy(fontWeight = FontWeight.Medium), ink, lines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(modifier: Modifier = Modifier, content: @Composable () -> Unit) = FlowRow(
    modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) { content() }

@Composable
fun Card(modifier: Modifier = Modifier, pane: Pane = readable(Pane.Card.copy(radius = 28.dp)), content: @Composable ColumnScope.() -> Unit) =
    Column(
        modifier.fillMaxWidth().glass(pane).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )

/** A pane to read long texts on: strong colours behind it stay a hint. */
@Composable
fun readable(pane: Pane): Pane = pane.copy(cover = maxOf(LocalTheme.current.look.glass.cover, 0.66f))

@Composable
fun Line(title: String, detail: String? = null, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) = Row(
    modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Say(title)
        if (detail != null) Say(detail, Type.Small, LocalTheme.current.soft)
    }
    trailing()
}

/** Around a white knob, which on the white panels of a light theme is only its shadow. */
private fun DrawScope.outline(theme: Theme, radius: Float, at: Offset) = drawCircle(theme.ink.copy(alpha = 0.26f), radius, at, style = Stroke(1.dp.toPx()))

@Composable
fun SwitchLine(title: String, detail: String?, on: Boolean, change: (Boolean) -> Unit) {
    val theme = LocalTheme.current
    val at by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 500f), label = "switch")
    val haptics = LocalHapticFeedback.current
    Line(
        title,
        detail,
        Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Switch) {
            haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            change(!on)
        },
    ) {
        Box(
            Modifier.size(52.dp, 31.dp).drawBehind {
                val round = CornerRadius(size.height / 2)
                drawRoundRect(theme.ink.copy(alpha = 0.16f), cornerRadius = round)
                drawRoundRect(theme.accent.copy(alpha = theme.accent.alpha * at), cornerRadius = round)
                val r = size.height / 2 - 2.5.dp.toPx()
                val x = size.height / 2 + (size.width - size.height) * at
                drawCircle(Color.Black.copy(alpha = 0.14f), r + 0.6.dp.toPx(), Offset(x, size.height / 2 + 1.dp.toPx()))
                drawCircle(Color.White, r, Offset(x, size.height / 2))
                outline(theme, r, Offset(x, size.height / 2))
            },
        )
    }
}

@Composable
fun Slider(title: String, value: Float, from: Float = 0f, to: Float = 1f, middle: Boolean = false, change: (Float) -> Unit) {
    val theme = LocalTheme.current
    val send by rememberUpdatedState(change)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Say(title, Type.Small, theme.soft)
        Box(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .semantics {
                    contentDescription = title
                    progressBarRangeInfo = ProgressBarRangeInfo(value, from..to)
                    setProgress { send(it.coerceIn(from, to)); true }
                }
                .pointerInput(from, to, middle) {
                    val knob = 14.dp.toPx()
                    fun at(x: Float): Float {
                        var part = ((x - knob) / (size.width - 2 * knob)).coerceIn(0f, 1f)
                        if (middle && kotlin.math.abs(part - 0.5f) < 0.025f) part = 0.5f
                        return from + (to - from) * part
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        // A vertical movement is the page scrolling, not the slider.
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (drag != null) {
                            send(at(drag.position.x))
                            horizontalDrag(drag.id) {
                                it.consume()
                                send(at(it.position.x))
                            }
                        } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) {
                            send(at(down.position.x))
                        }
                    }
                }
                .drawBehind {
                    val knob = 14.dp.toPx()
                    val y = size.height / 2
                    val x = knob + (size.width - 2 * knob) * ((value - from) / (to - from)).coerceIn(0f, 1f)
                    val thick = 6.dp.toPx()
                    val round = CornerRadius(thick / 2)
                    drawRoundRect(theme.ink.copy(alpha = 0.16f), Offset(knob / 2, y - thick / 2), Size(size.width - knob, thick), round)
                    val start = if (middle) size.width / 2 else knob / 2
                    drawRoundRect(theme.accent, Offset(minOf(start, x), y - thick / 2), Size(kotlin.math.abs(x - start), thick), round)
                    drawCircle(Color.Black.copy(alpha = 0.18f), knob * 0.88f, Offset(x, y + 1.5.dp.toPx()))
                    drawCircle(Color.White, knob * 0.84f, Offset(x, y))
                    outline(theme, knob * 0.84f, Offset(x, y))
                },
        )
    }
}

@Composable
fun Stepper(title: String, value: Int, range: IntRange, change: (Int) -> Unit) = Line(title) {
    val theme = LocalTheme.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (step in listOf(-1, 1)) {
            if (step == 1) Say("$value", Type.Head, modifier = Modifier.width(38.dp), align = TextAlign.Center)
            val can = value + step in range
            Box(
                Modifier
                    .press(enabled = can) { change(value + step) }
                    .semantics { contentDescription = "$title ${if (step < 0) "−" else "+"}" }
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(theme.ink.copy(alpha = 0.09f)),
                Alignment.Center,
            ) { GlyphIcon(if (step < 0) Glyph.Minus else Glyph.Plus, theme.ink.copy(alpha = if (can) 1f else 0.3f), size = 18.dp) }
        }
    }
}

@Composable
fun Field(
    value: TextFieldValue,
    hint: String,
    modifier: Modifier = Modifier,
    glyph: Glyph? = null,
    single: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    onGlass: Boolean = false,
    change: (TextFieldValue) -> Unit,
) {
    val theme = LocalTheme.current
    val ground = if (onGlass) {
        Modifier.glass(Pane.Pill.copy(radius = 23.dp))
    } else {
        Modifier.clip(RoundedCornerShape(16.dp)).background(theme.ink.copy(alpha = 0.09f))
    }
    BasicTextField(
        value,
        change,
        modifier.fillMaxWidth().then(ground),
        textStyle = Type.Body.copy(color = theme.ink),
        cursorBrush = SolidColor(theme.accent),
        singleLine = single,
        keyboardOptions = keyboard,
        keyboardActions = actions,
        decorationBox = { inner ->
            Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                if (glyph != null) {
                    GlyphIcon(glyph, theme.soft, size = 19.dp)
                    Spacer(Modifier.width(9.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.text.isEmpty()) Say(hint, colour = theme.soft, lines = 1)
                    inner()
                }
            }
        },
    )
}

/** The theme's colours to choose from. [chosen] is written as in a widget's file. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Swatches(names: List<String>, chosen: String?, pick: (String) -> Unit) {
    val theme = LocalTheme.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (name in names) {
            val colour = theme.named(name)
            Box(
                Modifier
                    .press { pick(name) }
                    .semantics { contentDescription = name }
                    .size(40.dp)
                    .drawBehind {
                        drawCircle(colour, size.minDimension * 0.36f)
                        drawCircle(theme.ink.copy(alpha = 0.25f), size.minDimension * 0.36f, style = Stroke(1.dp.toPx()))
                        if (name == chosen) drawCircle(theme.ink, size.minDimension * 0.47f, style = Stroke(2.dp.toPx()))
                    },
            )
        }
    }
}
