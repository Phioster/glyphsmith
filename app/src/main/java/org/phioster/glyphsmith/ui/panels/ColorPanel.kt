package org.phioster.glyphsmith.ui.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.phioster.glyphsmith.anim.QuantizeMethod
import org.phioster.glyphsmith.render.RenderSettings
import org.phioster.glyphsmith.render.ColorMode
import org.phioster.glyphsmith.ui.HexColorField
import org.phioster.glyphsmith.ui.SectionHeader
import org.phioster.glyphsmith.ui.StepperDropdown
import org.phioster.glyphsmith.ui.NameRow
import org.phioster.glyphsmith.ui.TerminalButton
import org.phioster.glyphsmith.ui.TerminalChip
import org.phioster.glyphsmith.ui.TerminalSlider
import org.phioster.glyphsmith.ui.TerminalToggle
import org.phioster.glyphsmith.ui.hexOf
import org.phioster.glyphsmith.ui.theme.Term
import kotlin.random.Random
import org.phioster.glyphsmith.core.color.Palettes
import org.phioster.glyphsmith.core.color.Palette
import org.phioster.glyphsmith.core.color.PaletteProvider
import org.phioster.glyphsmith.data.PaletteFile

/** How many colours the extraction offers to pull out — a short ramp or a rich one. */
private val EXTRACT_COUNTS = listOf(5, 8, 16)

/**
 * Character colour, palette and background — the original's Use Palette / Transparent
 * Background / Background Color block plus its Color Palette section, where the palette's
 * individual stops are editable.
 */
@Composable
fun ColorPanel(
    params: RenderSettings,
    onChange: (RenderSettings) -> Unit,
    onExtractPalette: (Int, QuantizeMethod) -> Unit,
    onExportPalette: () -> Unit,
    onImportPalette: (android.net.Uri) -> Unit,
    onKeepPalette: (String) -> Unit,
    onExportGradient: (org.phioster.glyphsmith.core.color.GradientStyle) -> Unit,
    imported: List<PaletteFile>,
    onApplyPalette: (PaletteFile) -> Unit,
    onForgetPalette: (String) -> Unit,
    favourites: Set<String>,
    onToggleFavourite: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = params.renderPalette()
    val categories = remember { Palettes.categories }
    var category by remember(params.paletteId) { mutableStateOf(Palettes.byId(params.paletteId).category) }
    val palettes = remember(category) { Palettes.inCategory(category) }

    Column(modifier.fillMaxWidth()) {
        if (!params.renderMode.takesColour) {
            Text(
                "this render mode draws in a colour of its own — choose it in SET. the settings " +
                    "below are kept for the other modes",
                color = Term.Amber,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        SectionHeader("character colour")

        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ColorMode.entries.forEach { mode ->
                TerminalChip(
                    label = mode.name,
                    selected = params.colorMode == mode,
                    onClick = {
                        onChange(params.copy(colorMode = mode))
                        // Source with a grey palette would show a grey picture and look like
                        // nothing happened; fetch the picture's own colours along with it.
                        val greyPixels = mode == ColorMode.SOURCE && !params.renderMode.isGlyph &&
                            palette.colors.all(::isGrey)
                        if (greyPixels) onExtractPalette(SOURCE_COLOURS, QuantizeMethod.MEDIAN_CUT)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val paletteSection: @Composable () -> Unit = {
            PaletteSection(
                params = params,
                onChange = onChange,
                onExtractPalette = onExtractPalette,
                onExportPalette = onExportPalette,
                onImportPalette = onImportPalette,
                onKeepPalette = onKeepPalette,
                onExportGradient = onExportGradient,
                imported = imported,
                onApplyPalette = onApplyPalette,
                onForgetPalette = onForgetPalette,
                favourites = favourites,
                onToggleFavourite = onToggleFavourite,
                categories = categories,
                category = category,
                onCategoryChange = { next ->
                    category = next
                    onChange(
                        params.copy(
                            paletteId = PaletteProvider.wireIdOf(Palettes.inCategory(next).first().id),
                            paletteOverride = emptyList(),
                        ),
                    )
                },
                palettes = palettes,
            )
        }

        when (params.colorMode) {
            ColorMode.SINGLE -> HexColorField(
                label = "ink colour",
                color = params.inkColor,
                onColorChange = { onChange(params.copy(inkColor = it)) },
            )

            ColorMode.SOURCE -> if (params.renderMode.isGlyph) {
                Text(
                    "glyphs take the average colour of the pixels they replace",
                    color = Term.InkFaint,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            } else {
                // The pixel path dithers the picture's own colours *into this palette*, so the
                // palette decides how colourful the result is. It used to be hidden in this mode,
                // which left a grey palette quietly turning every colour photo grey.
                Text(
                    "the picture's own colours are dithered into the palette below — a grey " +
                        "palette gives grey. extract one from the image for its real colours",
                    color = Term.InkFaint,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
                paletteSection()
            }

            ColorMode.PALETTE -> paletteSection()
        }

        SectionHeader("background")

        TerminalToggle(
            label = "transparent background",
            checked = params.transparentBackground,
            onCheckedChange = { onChange(params.copy(transparentBackground = it)) },
        )

        if (!params.transparentBackground) {
            HexColorField(
                label = "background colour",
                color = params.backgroundColor,
                onColorChange = { onChange(params.copy(backgroundColor = it)) },
            )
        }

        // A palette-coloured grid on a matching background is the usual reason an export
        // comes back blank; the swatch ramp above the background field makes that visible.
        PaletteRamp(palette.colors, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun PaletteSection(
    params: RenderSettings,
    onChange: (RenderSettings) -> Unit,
    onExtractPalette: (Int, QuantizeMethod) -> Unit,
    onExportPalette: () -> Unit,
    onImportPalette: (android.net.Uri) -> Unit,
    onKeepPalette: (String) -> Unit,
    onExportGradient: (org.phioster.glyphsmith.core.color.GradientStyle) -> Unit,
    imported: List<PaletteFile>,
    onApplyPalette: (PaletteFile) -> Unit,
    onForgetPalette: (String) -> Unit,
    favourites: Set<String>,
    onToggleFavourite: (String) -> Unit,
    categories: List<String>,
    category: String,
    onCategoryChange: (String) -> Unit,
    palettes: List<org.phioster.glyphsmith.core.color.Palette>,
) {
    val stops = params.activePalette().colors
    // Colours of one's own lie over a named palette whose name is no longer true of them: the
    // list then leads with what is really in use, under the name it was kept by.
    val own = if (params.paletteOverride.isEmpty()) {
        null
    } else {
        val name = imported.lastOrNull { PaletteFile.colorsOf(it) == params.paletteOverride }?.name ?: "custom"
        org.phioster.glyphsmith.core.color.Palette("", name, category, stops)
    }
    val listed = listOfNotNull(own) + palettes
    val named = Palettes.byId(params.paletteId).id
    val selected = if (own != null) 0 else listed.indexOfFirst { it.id == named }.coerceAtLeast(0)

    /** Locks are stored per index, so dropping a stop has to drop its lock with it. */
    fun locksFor(size: Int) = List(size) { params.isStopLocked(it) }

    Column(Modifier.fillMaxWidth()) {
        StepperDropdown(
            label = "palette category",
            items = categories,
            selectedIndex = categories.indexOf(category).coerceAtLeast(0),
            onSelect = { onCategoryChange(categories[it]) },
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            // Favourites are keyed on the palette's own short id, not on the wire id a
            // preset stores. Deliberately: they live in SharedPreferences, which has no
            // migration of any kind, so re-spelling them would silently unstar everything.
            val starred = Palettes.byId(params.paletteId).id
            TerminalButton(
                label = if (starred in favourites) "★" else "☆",
                accent = if (starred in favourites) Term.Amber else Term.InkDim,
                onClick = { onToggleFavourite(starred) },
            )
            Text(
                if (favourites.isEmpty()) {
                    "star the ones you keep coming back to"
                } else {
                    "${favourites.size} starred"
                },
                color = Term.InkFaint,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f).padding(top = 6.dp),
            )
        }
        StepperDropdown(
            label = "palette",
            items = listed,
            selectedIndex = selected,
            onSelect = {
                // The entry for one's own colours is where one already is.
                if (listed[it] !== own) {
                    onChange(
                        params.copy(
                            paletteId = PaletteProvider.wireIdOf(listed[it].id),
                            paletteOverride = emptyList(),
                            paletteLocks = emptyList(),
                        ),
                    )
                }
            },
            itemLabel = { if (it.id in favourites) "★ ${it.name}" else it.name },
        )

        var method by remember { mutableStateOf(QuantizeMethod.MEDIAN_CUT) }
        StepperDropdown(
            label = "extraction",
            items = QuantizeMethod.entries.toList(),
            selectedIndex = QuantizeMethod.entries.indexOf(method),
            onSelect = { method = QuantizeMethod.entries[it] },
            itemLabel = { it.label },
            itemDetail = {
                when (it) {
                    QuantizeMethod.MEDIAN_CUT -> "splits the colour cube — fast and exact"
                    QuantizeMethod.K_MEANS -> "follows where the pixels are — fairer, slower"
                }
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EXTRACT_COUNTS.forEach { count ->
                TerminalButton(
                    label = "image ×$count",
                    onClick = { onExtractPalette(count, method) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            "median cut splits the colour cube, so a few vivid pixels can claim a whole " +
                "slot; k-means follows where the pixels actually are, so an entry gets " +
                "spent on a colour that covers real area. Both come back sorted darkest first.",
            color = Term.InkFaint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )

        TerminalSlider(
            label = "palette depth",
            value = params.paletteDepth.toFloat(),
            range = 0f..RenderSettings.PALETTE_DEPTH_RANGE.last.toFloat(),
            valueText = if (params.paletteDepth == 0) {
                "all (${stops.size})"
            } else {
                "${params.paletteDepth} of ${stops.size}"
            },
            onValueChange = { value ->
                val depth = value.toInt()
                onChange(
                    params.copy(
                        paletteDepth = if (depth in 1 until RenderSettings.PALETTE_DEPTH_RANGE.first) {
                            0
                        } else {
                            depth
                        },
                    ),
                )
            },
        )

        PaletteWorkshopSection(
            stops = stops,
            locks = locksFor(stops.size),
            onStops = { next -> onChange(params.copy(paletteOverride = next.colors, paletteLocks = next.locks)) },
            onFromImage = { count -> onExtractPalette(count, QuantizeMethod.MEDIAN_CUT) },
            onExportGradient = onExportGradient,
        )
        Text(
            "COLORS",
            color = Term.InkDim,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        stops.forEachIndexed { index, stop ->
            val locked = params.isStopLocked(index)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(26.dp)
                        .border(1.dp, Term.InkDim, RectangleShape)
                        .background(Color(stop)),
                )
                Text(
                    hexOf(stop),
                    color = Term.Ink,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(top = 5.dp),
                )
                TerminalButton(
                    label = if (locked) "■" else "□",
                    accent = if (locked) Term.Amber else Term.Ink,
                    onClick = {
                        val locks = locksFor(stops.size).toMutableList()
                        locks[index] = !locked
                        onChange(params.copy(paletteOverride = stops, paletteLocks = locks))
                    },
                )
                TerminalButton(
                    label = "−",
                    enabled = stops.size > 2,
                    onClick = {
                        onChange(
                            params.copy(
                                paletteOverride = stops.filterIndexed { i, _ -> i != index },
                                paletteLocks = locksFor(stops.size)
                                    .filterIndexed { i, _ -> i != index },
                            ),
                        )
                    },
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TerminalButton(
                label = "add stop",
                onClick = {
                    onChange(
                        params.copy(
                            paletteOverride = stops + stops.last(),
                            paletteLocks = locksFor(stops.size) + false,
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            TerminalButton(
                label = "shuffle",
                enabled = stops.size > 1,
                onClick = {
                    onChange(
                        params.copy(
                            paletteOverride = Palettes.shuffle(
                                stops,
                                locksFor(stops.size),
                                Random.Default,
                            ),
                            paletteLocks = locksFor(stops.size),
                        ),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            TerminalButton(
                label = "reset",
                enabled = params.paletteOverride.isNotEmpty(),
                onClick = {
                    onChange(params.copy(paletteOverride = emptyList(), paletteLocks = emptyList()))
                },
                modifier = Modifier.weight(1f),
            )
        }
        val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(onImportPalette)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TerminalButton(
                label = "export palette",
                onClick = onExportPalette,
                modifier = Modifier.weight(1f),
            )
            TerminalButton(
                label = "import palette",
                onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) },
                modifier = Modifier.weight(1f),
            )
        }
        // The colours in use, kept under a name: extracted or edited ones had no way onto the shelf.
        var naming by remember { mutableStateOf(false) }
        TerminalButton(
            label = if (naming) "keep in app ▾" else "keep in app ▸",
            onClick = { naming = !naming },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
        )
        if (naming) {
            NameRow("name of the palette", "keep") {
                onKeepPalette(it)
                naming = false
            }
        }
        Text(
            "a palette file is just a name and a list of hex colours — editable by hand, " +
                "and re-sorted by luminance on the way back in. One file or a pack of them; " +
                "what you open or keep stays below",
            color = Term.InkFaint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )

        ImportedPalettes(imported, onApplyPalette, onForgetPalette)
        Text(
            "■ pins a stop against the shuffle",
            color = Term.InkFaint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )

        if (stops.isNotEmpty()) {
            HexColorField(
                label = "edit last stop",
                color = stops.last(),
                onColorChange = { edited ->
                    onChange(params.copy(paletteOverride = stops.dropLast(1) + edited))
                },
            )
        }
    }
}

/**
 * The palettes this device has been given, as opposed to the ones it was built with.
 *
 * Kept apart from the category dropdown rather than folded into it, and that is the shape of the
 * decision underneath: a shipped palette has an id a preset can name, and an imported one does
 * not — it is a set of colours somebody handed over this morning. Listing the two together would
 * suggest they are the same kind of thing, and the first person to save a preset against one and
 * send it somewhere would find out that they are not.
 *
 * Absent entirely until something has been imported. An empty shelf explaining itself is a
 * paragraph every user reads once and then scrolls past forever.
 */
@Composable
private fun ImportedPalettes(
    imported: List<PaletteFile>,
    onApply: (PaletteFile) -> Unit,
    onForget: (String) -> Unit,
) {
    if (imported.isEmpty()) return

    Text(
        "KEPT",
        color = Term.InkDim,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = 10.dp),
    )
    imported.forEach { file ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // The colours themselves, because a name is not what anyone is choosing by.
            PaletteRamp(
                PaletteFile.colorsOf(file),
                Modifier.weight(1f).padding(top = 4.dp),
            )
            Text(
                file.name,
                color = Term.Ink,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(top = 5.dp),
            )
            TerminalButton(label = "use", onClick = { onApply(file) })
            TerminalButton(
                label = "[del]",
                accent = Term.Amber,
                onClick = { onForget(file.name) },
            )
        }
    }
    Text(
        "these stay on this device. A preset made from one carries the colours themselves, " +
            "so it still opens where the file was never seen",
        color = Term.InkFaint,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun PaletteRamp(colors: List<Int>, modifier: Modifier = Modifier) {
    if (colors.size < 2) return
    Box(
        modifier
            .fillMaxWidth()
            .height(14.dp)
            .border(1.dp, Term.InkFaint, RectangleShape)
            .background(Brush.horizontalGradient(colors.map { Color(it) })),
    )
}

/** How many colours a first tap on source fetches from the picture. */
private const val SOURCE_COLOURS = 16

private const val GREY_SLACK = 6

/** Whether [color] has no hue to speak of. */
private fun isGrey(color: Int): Boolean {
    val r = color shr 16 and 0xFF
    val g = color shr 8 and 0xFF
    val b = color and 0xFF
    return maxOf(r, g, b) - minOf(r, g, b) <= GREY_SLACK
}
