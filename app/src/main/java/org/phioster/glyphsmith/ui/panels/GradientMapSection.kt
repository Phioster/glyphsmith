package org.phioster.glyphsmith.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.phioster.glyphsmith.core.color.GradientStyle
import org.phioster.glyphsmith.core.color.PaletteWorkshop
import org.phioster.glyphsmith.effects.GradientMapParams
import org.phioster.glyphsmith.ui.TerminalButton
import org.phioster.glyphsmith.ui.TerminalChip
import org.phioster.glyphsmith.ui.TerminalSlider
import org.phioster.glyphsmith.ui.TerminalToggle

/** Gradient map controls; [palette] is the picture's palette, which the workshop edits. */
@Composable
internal fun GradientMapSection(
    params: GradientMapParams,
    palette: List<Int>,
    move: MoveHandler,
    onChange: (GradientMapParams) -> Unit,
) {
    EffectSection("gradient map", params.enabled, move, { onChange(params.copy(enabled = it)) }) {
        val strip = PaletteWorkshop.gradient(
            params.colors,
            if (params.stepped) GradientStyle.STEPS else GradientStyle.SMOOTH,
            STRIP, 1,
        ).let { if (params.reversed) it.reversedArray() else it }
        Row(Modifier.fillMaxWidth().height(14.dp).padding(vertical = 2.dp)) {
            strip.forEach { c -> Box(Modifier.weight(1f).fillMaxHeight().background(Color(c))) }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TerminalChip("smooth", !params.stepped, { onChange(params.copy(stepped = false)) }, Modifier.weight(1f))
            TerminalChip("steps", params.stepped, { onChange(params.copy(stepped = true)) }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TerminalButton(
                label = "picture palette",
                // Copied, not linked: a saved look keeps its gradient when the palette changes.
                onClick = { onChange(params.copy(colors = PaletteWorkshop.sorted(palette))) },
                enabled = palette.size >= 2,
                modifier = Modifier.weight(1f),
            )
            TerminalButton(
                label = "default",
                onClick = { onChange(params.copy(colors = GradientMapParams.DEFAULT_COLORS)) },
                modifier = Modifier.weight(1f),
            )
        }
        TerminalToggle("reversed", params.reversed, { onChange(params.copy(reversed = it)) })
        TerminalSlider(
            "amount", params.amount.toFloat(), 0f..100f,
            { onChange(params.copy(amount = it.toInt())) },
            valueText = "${params.amount}/100",
        )
    }
}

private const val STRIP = 48
