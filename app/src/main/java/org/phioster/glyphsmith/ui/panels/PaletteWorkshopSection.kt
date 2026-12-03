package org.phioster.glyphsmith.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import org.phioster.glyphsmith.core.color.GradientStyle
import org.phioster.glyphsmith.core.color.Harmony
import org.phioster.glyphsmith.core.color.Lch
import org.phioster.glyphsmith.core.color.Oklch
import org.phioster.glyphsmith.core.color.PaletteWorkshop
import org.phioster.glyphsmith.core.color.Stops
import org.phioster.glyphsmith.core.color.Palettes
import org.phioster.glyphsmith.ui.HexColorField
import org.phioster.glyphsmith.ui.TerminalButton
import org.phioster.glyphsmith.ui.TerminalChip
import org.phioster.glyphsmith.ui.TerminalSlider
import org.phioster.glyphsmith.ui.hexOf
import org.phioster.glyphsmith.ui.theme.Term
import kotlin.math.hypot
import kotlin.random.Random

/** The workshop as its own part of COLOUR, working on the palette the picture is drawn in. */
@Composable
fun PaletteWorkshopPanel(
    params: org.phioster.glyphsmith.render.RenderSettings,
    onChange: (org.phioster.glyphsmith.render.RenderSettings) -> Unit,
    onFromImage: (Int) -> Unit,
    onExportGradient: (GradientStyle) -> Unit,
) {
    if (params.colorMode == org.phioster.glyphsmith.render.ColorMode.SINGLE) {
        Text(
            "the picture is drawn in one ink colour — choose PALETTE or SOURCE under colour to work with these",
            color = Term.Amber,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(vertical = 6.dp),
        )
    }
    val stops = params.activePalette().colors
    PaletteWorkshopSection(
        stops = stops,
        locks = List(stops.size) { params.isStopLocked(it) },
        onStops = { next -> onChange(params.copy(paletteOverride = next.colors, paletteLocks = next.locks)) },
        onFromImage = onFromImage,
        onExportGradient = onExportGradient,
    )
}

/** The most colours the plane accepts; beyond that a palette stops being one. */
private const val MAX_STOPS = 32

/**
 * The palette workshop: the colours in use as a strip, and as dots on a plane of hue (across) and
 * lightness (up), dot size = saturation. Every edit lands sorted dark to light, locks travelling
 * with their colours.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaletteWorkshopSection(
    stops: List<Int>,
    locks: List<Boolean>,
    onStops: (Stops) -> Unit,
    onFromImage: (Int) -> Unit,
    onExportGradient: (GradientStyle) -> Unit,
) {
    if (stops.isEmpty()) return

    var selected by remember { mutableIntStateOf(0) }
    var style by remember { mutableStateOf(GradientStyle.SMOOTH) }
    val sel = selected.coerceIn(0, stops.lastIndex)
    val lockList = List(stops.size) { locks.getOrElse(it) { false } }

    /** Re-sorts and keeps the same colour selected after the sort. */
    fun commit(colors: List<Int>, newLocks: List<Boolean>, keep: Int?) {
        val pairs = colors.zip(newLocks).sortedBy { Oklch.of(it.first).l }
        val next = Stops(pairs.map { it.first }, pairs.map { it.second })
        if (keep != null) selected = next.colors.indexOf(keep).coerceAtLeast(0)
        onStops(next)
    }

    Column(Modifier.fillMaxWidth()) {
        // the strip: hex and lightness, kept low so the plane fits on the same screen
        Row(Modifier.fillMaxWidth().height(40.dp)) {
            stops.forEachIndexed { i, c ->
                val lch = Oklch.of(c)
                val text = if (lch.l > 0.6f) Color.Black else Color.White
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .background(Color(c))
                        .border(if (i == sel) 2.dp else 0.dp, if (i == sel) Color.White else Color.Transparent, RectangleShape)
                        .clickable { selected = i }
                        .padding(2.dp),
                ) {
                    if (stops.size <= 8) {
                        Text("HEX\nL ${(lch.l * 100).toInt()}".replace("HEX", hexOf(c).drop(1)), color = text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        // the gradient those colours make
        Canvas(Modifier.fillMaxWidth().height(10.dp).padding(top = 2.dp)) {
            val w = size.width.toInt().coerceAtLeast(1)
            val row = PaletteWorkshop.gradient(stops, style, w.coerceAtMost(512), 1)
            val step = size.width / row.size
            row.forEachIndexed { x, c ->
                drawRect(Color(c), Offset(x * step, 0f), androidx.compose.ui.geometry.Size(step + 1f, size.height))
            }
        }

        // two rows of three, so every label is whole
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TerminalButton("+ add", enabled = stops.size < MAX_STOPS, modifier = Modifier.weight(1f), onClick = {
                val c = PaletteWorkshop.added(Oklch.of(stops[sel]).h + 30f, Oklch.of(stops[sel]).l)
                commit(stops + c, lockList + false, c)
            })
            TerminalButton("even", modifier = Modifier.weight(1f), onClick = { onStops(PaletteWorkshop.equalize(stops, lockList)) })
            TerminalButton("ramp", modifier = Modifier.weight(1f), onClick = { onStops(PaletteWorkshop.ramp(stops, lockList)) })
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TerminalButton("mix", modifier = Modifier.weight(1f), onClick = {
                onStops(Stops(Palettes.shuffle(stops, lockList, Random.Default), lockList))
            })
            TerminalButton("random", modifier = Modifier.weight(1f), onClick = { onStops(PaletteWorkshop.random(stops, lockList, Random.Default)) })
            TerminalButton("from img", modifier = Modifier.weight(1f), onClick = { onFromImage(stops.size) })
        }

        Plane(
            stops = stops,
            selected = sel,
            onSelect = { selected = it },
            onMove = { i, hue, light ->
                if (!lockList[i]) {
                    val moved = PaletteWorkshop.moved(stops[i], hue, light)
                    commit(stops.toMutableList().also { it[i] = moved }, lockList, moved)
                }
            },
            onAdd = { hue, light ->
                if (stops.size < MAX_STOPS) {
                    val c = PaletteWorkshop.added(hue, light)
                    commit(stops + c, lockList + false, c)
                }
            },
        )
        Text(
            "drag a dot · tap empty space to add · size = saturation",
            color = Term.InkFaint,
            style = MaterialTheme.typography.bodySmall,
        )

        // below the plane one part at a time, so the whole workshop fits on a screen
        var part by remember { mutableIntStateOf(0) }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("colour ${sel + 1}", "harmony", "gradient").forEachIndexed { i, label ->
                TerminalChip(label, selected = part == i, onClick = { part = i }, modifier = Modifier.weight(1f))
            }
        }
        val current = stops[sel]
        val lch = Oklch.of(current)
        fun edit(next: Lch) {
            if (lockList[sel]) return
            val c = Oklch.toArgb(next)
            commit(stops.toMutableList().also { it[sel] = c }, lockList, c)
        }
        when (part) {
            0 -> {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HexColorField(label = "hex", color = current, modifier = Modifier.weight(1f), onColorChange = { c ->
                        if (!lockList[sel]) commit(stops.toMutableList().also { it[sel] = c or (0xFF shl 24) }, lockList, c or (0xFF shl 24))
                    })
                    TerminalButton(
                        label = if (lockList[sel]) "locked" else "lock",
                        accent = if (lockList[sel]) Term.Amber else Term.Ink,
                        onClick = { onStops(Stops(stops, lockList.toMutableList().also { it[sel] = !it[sel] })) },
                    )
                    TerminalButton("✕", enabled = stops.size > 2, onClick = {
                        selected = (sel - 1).coerceAtLeast(0)
                        onStops(Stops(stops.filterIndexed { i, _ -> i != sel }, lockList.filterIndexed { i, _ -> i != sel }))
                    })
                }
                TerminalSlider("hue", lch.h, 0f..360f, { edit(lch.copy(h = it)) }, valueText = "${lch.h.toInt()}°")
                TerminalSlider("light", lch.l, 0f..1f, { edit(lch.copy(l = it)) }, valueText = "${(lch.l * 100).toInt()}")
                TerminalSlider("saturation", lch.c, 0f..0.32f, { edit(lch.copy(c = it)) }, valueText = "${(lch.c * 300).toInt()}")
            }
            1 -> FlowRow(
                Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Harmony.entries.forEach { kind ->
                    TerminalButton(kind.label, onClick = {
                        val made = PaletteWorkshop.harmony(current, kind, stops.size.coerceAtLeast(4))
                        selected = 0
                        onStops(Stops(made, List(made.size) { false }))
                    })
                }
                Text(
                    "builds a new palette around colour ${sel + 1}",
                    color = Term.InkFaint,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            else -> Column(Modifier.padding(top = 6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GradientStyle.entries.forEach { s ->
                        TerminalChip(s.label, selected = style == s, onClick = { style = s }, modifier = Modifier.weight(1f))
                    }
                }
                TerminalButton(
                    "export gradient png",
                    onClick = { onExportGradient(style) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
    }
}

/** Hue across, lightness up; one dot per colour, its size the colour's saturation. */
@Composable
private fun Plane(
    stops: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onMove: (Int, Float, Float) -> Unit,
    onAdd: (Float, Float) -> Unit,
) {
    // Gestures keyed on Unit and reading the latest values: the palette changes during a drag.
    val current by rememberUpdatedState(stops)
    val chosen by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val move by rememberUpdatedState(onMove)
    val add by rememberUpdatedState(onAdd)
    val grid = Term.InkFaint
    val ring = Color.White

    val inset = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }

    /** Where a colour sits on the plane, kept [inset] from the edges so no dot is cut off. */
    fun spot(l: Lch, w: Float, h: Float) = Offset(inset + l.h / 360f * (w - 2 * inset), inset + (1f - l.l) * (h - 2 * inset))
    fun hueAt(x: Float, w: Float) = ((x - inset) / (w - 2 * inset)).coerceIn(0f, 1f) * 360f
    fun lightAt(y: Float, h: Float) = (1f - (y - inset) / (h - 2 * inset)).coerceIn(0.02f, 0.98f)

    fun dotAt(p: Offset, w: Float, h: Float): Int? {
        var best: Int? = null
        var bestD = Float.MAX_VALUE
        current.forEachIndexed { i, c ->
            val l = Oklch.of(c)
            val o = spot(l, w, h)
            val d = hypot(p.x - o.x, p.y - o.y)
            if (d < bestD) { bestD = d; best = i }
        }
        return if (bestD < 28f * 2.5f) best else null
    }

    Canvas(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2.2f)
            .padding(top = 8.dp)
            .border(1.dp, Term.InkFaint, RectangleShape)
            .background(Term.Surface)
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val hit = dotAt(p, size.width.toFloat(), size.height.toFloat())
                    if (hit != null) select(hit)
                    else add(hueAt(p.x, size.width.toFloat()), lightAt(p.y, size.height.toFloat()))
                }
            }
            .pointerInput(Unit) {
                var dragging: Int? = null
                detectDragGestures(
                    onDragStart = { p ->
                        dragging = dotAt(p, size.width.toFloat(), size.height.toFloat())
                        dragging?.let(select)
                    },
                    onDragEnd = { dragging = null },
                    onDragCancel = { dragging = null },
                ) { change, _ ->
                    if (dragging != null) {
                        val p = change.position
                        val hue = hueAt(p.x, size.width.toFloat())
                        val light = lightAt(p.y, size.height.toFloat())
                        // the dot re-sorts under the finger, so follow the one now selected
                        move(chosen, hue, light)
                    }
                }
            },
    ) {
        for (k in 1..5) {
            val x = size.width * k / 6f
            drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f)
        }
        for (k in 1..4) {
            val y = size.height * k / 5f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
        }
        // a hue strip along the bottom edge
        val band = 6.dp.toPx()
        for (k in 0 until 72) {
            drawRect(
                Color(Oklch.toArgb(Lch(0.7f, 0.13f, k * 5f))),
                Offset(size.width * k / 72f, size.height - band),
                androidx.compose.ui.geometry.Size(size.width / 72f + 1f, band),
            )
        }
        stops.forEachIndexed { i, c ->
            val l = Oklch.of(c)
            val center = spot(l, size.width, size.height)
            val r = 6.dp.toPx() + l.c * 40.dp.toPx()
            drawCircle(Color(c), r, center)
            drawCircle(
                if (i == selected) ring else ring.copy(alpha = 0.5f),
                r,
                center,
                style = Stroke(if (i == selected) 3.dp.toPx() else 1.dp.toPx()),
            )
        }
    }
}
