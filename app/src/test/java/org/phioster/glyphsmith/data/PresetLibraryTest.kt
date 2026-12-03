package org.phioster.glyphsmith.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.phioster.glyphsmith.anim.AnimTarget
import org.phioster.glyphsmith.render.RenderSettings
import org.phioster.glyphsmith.glyph.CharacterSets
import org.phioster.glyphsmith.render.ColorMode
import org.phioster.glyphsmith.core.dither.DitherCategory
import org.phioster.glyphsmith.core.dither.DitherMode
import org.phioster.glyphsmith.core.color.PaletteProvider
import org.phioster.glyphsmith.core.color.Palettes
import org.phioster.glyphsmith.core.image.Pixels
import org.phioster.glyphsmith.effects.EffectId
import org.phioster.glyphsmith.render.CellSampler
import org.phioster.glyphsmith.render.PixelDitherRenderer
import org.phioster.glyphsmith.render.QuantisePass
import org.phioster.glyphsmith.render.RenderMode
import java.security.MessageDigest

class PresetLibraryTest {

    private val presets = PresetLibrary.builtIns

    /** The bench, which is not part of the curated library and is not counted with it. */
    private val lab = presets.filter { it.category == PresetStore.CATEGORY_LAB }

    /** What the picker presents as the library. */
    private val curated = presets - lab.toSet()

    private val glyphArt = curated.filter { it.category == PresetStore.CATEGORY_GLYPH }

    // --- the library, exactly as it ships -----------------------------------------------

    /**
     * Every built-in, in order, as name, shelf, render module and algorithm.
     *
     * The library moved out of [PresetStore] and into [PresetLibrary] as a straight lift, and
     * "straight" is a claim that needs checking rather than asserting: a list this long is
     * exactly the kind of thing a move can quietly reorder or drop one entry from. This is the
     * table of contents, written down, so that any change to what ships — an addition, a
     * removal, a rename, a different shelf, a different algorithm, a different order — arrives
     * as a diff somebody chose to make instead of as a surprise.
     *
     * Editing the library means editing this. That is the point of it.
     */
    private val fingerprint = """
        one bit|CLASSIC|PurePixel|FLOYD_STEINBERG
        soft grain|CLASSIC|PurePixel|ATKINSON
        hard threshold|CLASSIC|PurePixel|NONE
        chalk on slate|CLASSIC|PurePixel|SMOOTH_DIFFUSE
        blocks|CLASSIC|PurePixel|NONE
        orb diffuse|DIFFUSION|PurePixel|DIFFUSE_Y
        line diffuse|DIFFUSION|PurePixel|DIFFUSE_X
        cracked|DIFFUSION|PurePixel|CRACKED_DIFFUSE
        edge keeper|DIFFUSION|PurePixel|CONTRAST_AWARE_Y
        riemersma walk|DIFFUSION|PurePixel|RIEMERSMA
        spiral grain|DIFFUSION|PurePixel|VORTEX_DIFFUSION
        ash and mauve|ORDERED|PurePixel|BAYER_8
        bayer eight|ORDERED|PurePixel|BAYER_8
        bayer two|ORDERED|PurePixel|BAYER_2
        blue noise|ORDERED|PurePixel|BLUE_NOISE_32
        clustered dot|ORDERED|PurePixel|CLUSTER_8
        broken bayer|ORDERED|PurePixel|BAYER_8
        waveform|PATTERN|PurePixel|MOD_WAVE
        ripple|PATTERN|PurePixel|MOD_RINGS
        honeycomb|PATTERN|PurePixel|BEEHIVE
        orbital|PATTERN|PurePixel|MOD_ORB
        scanlines|PATTERN|PurePixel|MOD_LINES
        pen and ink|PATTERN|PurePixel|CROSSHATCH
        stipple study|PATTERN|PurePixel|STIPPLING
        copperplate|PATTERN|PurePixel|DOTTED_LINES
        survey map|PATTERN|PurePixel|TOPOGRAPHY
        hot iron|PATTERN|PurePixel|MOD_ORB
        modulation cyberpunk|PATTERN|PurePixel|NONE
        wave weave|PATTERN|PurePixel|WAVE_DIFFUSE
        orb lattice|PATTERN|PurePixel|ORB_DIFFUSE
        loose weave|PATTERN|PurePixel|CUSTOM_SCREEN
        standing signal|PATTERN|PurePixel|NONE
        newsprint|PRINT|PurePixel|NONE
        duplicator print|PRINT|PurePixel|NONE
        process rosette|PRINT|PurePixel|PRINT_PATTERN
        press halftone|PRINT|PurePixel|BLOCK_TONE
        low bit halftone|PRINT|PurePixel|BIT_TONE
        spot colour print|PRINT|PurePixel|NONE
        riso two colour|PRINT|PurePixel|CLUSTER_4
        low poly|GEOMETRY|PurePixel|LOW_POLY
        hex tiles|GEOMETRY|PurePixel|HEXA_POLY
        camouflage|GEOMETRY|PurePixel|CAMO
        tile floor|GEOMETRY|PurePixel|SQUARE_MOSAIC
        dot grid|GEOMETRY|PurePixel|CIRCLE_GRID
        bubble grid|GEOMETRY|ShapeShifter|NONE
        star field|GEOMETRY|ShapeShifter|NONE
        cross stitch|GEOMETRY|ShapeShifter|NONE
        ring halftone|GEOMETRY|ShapeShifter|NONE
        turning stars|GEOMETRY|ShapeShifter|NONE
        custom bayer|GEOMETRY|ShapeShifter|NONE
        red hearts|GEOMETRY|ShapeShifter|NONE
        heart glow|GEOMETRY|ShapeShifter|NONE
        gameboy|COLOR|PurePixel|NONE
        c64 lores|COLOR|PurePixel|BAYER_4
        vapour wash|COLOR|PurePixel|FLOYD_STEINBERG
        oklab crush|COLOR|PurePixel|NONE
        duotone grain|COLOR|PurePixel|NONE
        glitch|GLITCH|PurePixel|ARTIFACT_GLITCH
        databend|GLITCH|PurePixel|NONE
        crt|GLITCH|PurePixel|NONE
        crt arcade monitor|GLITCH|PurePixel|BAYER_4
        tape damage|GLITCH|PurePixel|ATKINSON_VHS
        vhs dub|GLITCH|PurePixel|NONE
        meltdown|GLITCH|PurePixel|NONE
        shredder|GLITCH|PurePixel|NONE
        analog error|GLITCH|PurePixel|NONE
        neon contours|GLITCH|PurePixel|NONE
        drifting wave|MOTION|PurePixel|MOD_WAVE
        holo tilt|MOTION|PurePixel|FLOYD_STEINBERG
        dead channel|MOTION|PurePixel|FLOYD_STEINBERG
        night watch|MOTION|PurePixel|FLOYD_STEINBERG
        strip light hum|MOTION|PurePixel|FLOYD_STEINBERG
        bad signal|MOTION|PurePixel|NONE
        static storm|MOTION|PurePixel|NONE
        rolling glow|MOTION|PurePixel|NONE
        phosphor relief|MOTION|PurePixel|MOD_LINES
        drifting orbs|MOTION|PurePixel|MOD_ORB
        triad tube|MOTION|PurePixel|TRIAD_GRID
        floating lights|MOTION|PurePixel|BAYER_8
        diagonal drift|MOTION|PurePixel|ATKINSON
        silver halide|CLASSIC|PurePixel|FLOYD_STEINBERG
        oil study|CLASSIC|PurePixel|FLOYD_STEINBERG
        flaking fresco|CLASSIC|PurePixel|FLOYD_STEINBERG
        y2k chrome|COLOR|PurePixel|FLOYD_STEINBERG
        mcbling|COLOR|PurePixel|FLOYD_STEINBERG
        vaporwave|COLOR|PurePixel|BAYER_4
        old web|COLOR|PurePixel|BAYER_4
        dreamcore|COLOR|PurePixel|FLOYD_STEINBERG
        holo foil|COLOR|PurePixel|FLOYD_STEINBERG
        analog film|COLOR|PurePixel|FLOYD_STEINBERG
        woodcut lines|PRINT|PurePixel|WOODCUT_PARALLEL
        woodcut lines ember|PRINT|PurePixel|WOODCUT_PARALLEL
        woodcut contour|PRINT|PurePixel|WOODCUT_CONTOUR
        woodcut contour ember|PRINT|PurePixel|WOODCUT_CONTOUR
        woodcut hatch|PRINT|PurePixel|WOODCUT_CROSSHATCH
        woodcut hatch ember|PRINT|PurePixel|WOODCUT_CROSSHATCH
        white line cut|PRINT|PurePixel|WOODCUT_OUTLINE
        white line cut ember|PRINT|PurePixel|WOODCUT_OUTLINE
        woodcut block|PRINT|PurePixel|WOODCUT_BLOCK
        woodcut block ember|PRINT|PurePixel|WOODCUT_BLOCK
        cyanotype|PRINT|PurePixel|FLOYD_STEINBERG
        technical drawing|PRINT|PurePixel|FLOYD_STEINBERG
        hex screen|PRINT|PurePixel|FLOYD_STEINBERG
        crumpled flyer|PRINT|PurePixel|FLOYD_STEINBERG
        oil slick|COLOR|PurePixel|FLOYD_STEINBERG
        cyberpunk rain|COLOR|PurePixel|BAYER_4
        ps1 horror|COLOR|PurePixel|BAYER_4
        backrooms|COLOR|PurePixel|FLOYD_STEINBERG
        game boy camera|COLOR|PurePixel|BAYER_4
        akahana|COLOR|PurePixel|BAYER_4
        dark fantasy|COLOR|PurePixel|STUCKI
        alien core|COLOR|PurePixel|BAYER_4
        indie sleaze|COLOR|PurePixel|ATKINSON
        night film|COLOR|PurePixel|ATKINSON
        instant film|COLOR|PurePixel|ATKINSON
        instant print|COLOR|PurePixel|ATKINSON
        infrared|COLOR|PurePixel|ATKINSON
        dusk gradient|COLOR|PurePixel|ATKINSON
        analog horror|GLITCH|PurePixel|FLOYD_STEINBERG
        giallo|COLOR|PurePixel|FLOYD_STEINBERG
        weirdcore|GLITCH|PurePixel|BAYER_4
        found footage|GLITCH|PurePixel|FLOYD_STEINBERG
        poolrooms|COLOR|PurePixel|BAYER_4
        synthwave|COLOR|PurePixel|FLOYD_STEINBERG
        vhs night|GLITCH|PurePixel|FLOYD_STEINBERG
        frutiger aero|COLOR|PurePixel|FLOYD_STEINBERG
        modulation lines|MOTION|PurePixel|MOD_LINES
        waveform glitch|MOTION|PurePixel|MOD_WAVE
        cyberpunk|MOTION|PurePixel|NONE
        gemstone|MOTION|PurePixel|MOD_ORB
        matrix particles|MOTION|PurePixel|NONE
        winding vortex|MOTION|PurePixel|VORTEX
        breathing contours|MOTION|PurePixel|TOPOGRAPHY
        ripple peaks|MOTION|PurePixel|RADIAL_PEAKS
        moire drift|MOTION|PurePixel|SINE_DISTORT
        waveform scan|MOTION|PurePixel|WAVEFORM
        spinning burst|MOTION|PurePixel|RADIAL_BURST
        tearing signal|MOTION|PurePixel|GLITCH
        crawling hatch|MOTION|PurePixel|CROSSHATCH
        pulsing stipple|MOTION|PurePixel|STIPPLING
        rolling gridlock|MOTION|PurePixel|GRIDLOCK
        shifting facets|MOTION|PurePixel|LOW_POLY
        warming tube|MOTION|PurePixel|BAYER_4
        signal bloom|MOTION|PurePixel|MOD_WAVE
        forming|MOTION|PurePixel|FLOYD_STEINBERG
        two pass screen|LAYERED|PurePixel|CLUSTER_8
        offset plates|LAYERED|PurePixel|FLOYD_STEINBERG
        oscilloscope|GEOMETRY|Oscilloscope|NONE
        amber scope|GEOMETRY|Oscilloscope|NONE
        pulsar|GEOMETRY|Oscilloscope|NONE
        scope sweep|GEOMETRY|Oscilloscope|NONE
        scope drift|GEOMETRY|Oscilloscope|NONE
        scope wave|GEOMETRY|Oscilloscope|NONE
        flow ascii|GLYPH|FlowAscii|NONE
        ascii fur|GLYPH|FlowAscii|NONE
        moonlit ascii|GLYPH|FlowAscii|NONE
        terminal hologram|GLYPH|FlowAscii|NONE
        terminal|GLYPH|GlyphMatrix|NONE
        phosphor|GLYPH|GlyphMatrix|NONE
        tube glyphs|GLYPH|GlyphMatrix|NONE
        matrix reveal|GLYPH|GlyphMatrix|NONE
        braille|GLYPH|GlyphMatrix|NONE
        matrix|GLYPH|GlyphMatrix|NONE
        monogram|GLYPH|GlyphMatrix|NONE
        ascii poster|GLYPH|GlyphMatrix|NONE
        blueprint|GLYPH|GlyphMatrix|NONE
        engraving|GLYPH|GlyphMatrix|NONE
        breathing|GLYPH|GlyphMatrix|NONE
        floyd-steinberg|LAB|PurePixel|FLOYD_STEINBERG
        atkinson|LAB|PurePixel|ATKINSON
        ostromoukhov|LAB|PurePixel|OSTROMOUKHOV
        shiau-fan|LAB|PurePixel|SHIAU_FAN
        dot diffusion|LAB|PurePixel|DOT_DIFFUSION
        fractal walk|LAB|PurePixel|FRACTAL_DIFFUSE
    """.trimIndent().trim()

    /**
     * And the rest of it: every effect, every parameter, the animation, the layers, the
     * palettes — the whole library as it is actually written to disk, reduced to one hash.
     *
     * The fingerprint above covers what a person reads in the picker. This covers what the
     * renderer reads, which no readable list could hold. Together they are the statement that
     * the extraction changed nothing at all.
     *
     * Taken over [PresetSchema.encode] rather than over the objects, because that is the form
     * that has to stay stable: it is what a user's file is compared against and what an export
     * hands to somebody else.
     *
     * It has moved three times, and each move was checked rather than pasted in:
     *
     * - **schema 4**, when a palette stopped being named by a bare id. Diffing the encoded
     *   library against the old one showed nothing but `schemaVersion` and 91 `paletteId` values.
     * - **animation target ids** (2026-08-05), when a track stopped naming its target with the
     *   Kotlin constant. The same diff showed **2002 changed lines, all of them `"target"`** —
     *   979 track targets and 22 segment targets, rewritten from `GLOW_DIRECTION` to
     *   `anim.glow-direction`. No `schemaVersion`, and nothing the renderer reads. That is what
     *   makes the new digest a spelling change rather than a change to the shipped library.
     * - **five new animation targets** (2026-08-05), when the effects that shipped after the
     *   animation system became animatable. Every preset carries an entry per target, so the
     *   diff was 4095 lines — and **zero deletions**. Every added block is a track with
     *   `"enabled": false`, which is what makes five new targets across eighty-nine presets a
     *   longer file rather than five effects switching themselves on.
     *
     * - **three new presets** (2026-08-05): `warming tube`, `signal bloom`, `forming`. Zero
     *   deletions each, exactly one `"name"` in each diff. Adding a preset is the one change
     *   that is meant to move this hash, and the check is that it moved by exactly one entry.
     * - **a seventeenth animation target** (2026-08-05), in the same step as `forming`. Every
     *   preset carries an entry per target, so that added 94 `anim.source-brightness` tracks
     *   across 92 presets and 2 layers — and exactly **two** `"enabled": true` in the whole
     *   diff, both of them the new preset's own. A target that arrived switched on anywhere
     *   else would have shown up as a third.
     *
     * - **an axis on the modulation-lines effect** (2026-08-05). Every preset carries the whole
     *   effect stack, so a new field appears in all of them: 94 added `"axis"` lines, zero
     *   deletions, and **every one of them `HORIZONTAL`** — the value the pass drew before the
     *   parameter existed. That is the check that a new field defaulted to the old behaviour.
     *
     * - **an imported-screen field on the settings** (2026-08-05). 94 added `"screenOverride"`
     *   lines, zero deletions, every one of them empty — a document that has imported no screen
     *   says so, and none of the shipped presets has.
     *
     * - **four presets for the styles that shipped without one** (2026-08-05). Zero deletions,
     *   exactly four `"name"` entries. Adding presets is the one change meant to move this.
     *
     * - **`ash and mauve`** (2026-10-28), the look of a game. One new `"name"`, nothing deleted.
     * - **Layer pictures** (2026-11-11): a layer gains `image`, empty in every shipped preset.
     *   Checked locally: with the key stripped, the library hashed to the previous digest exactly.
     * - **Contour lines and heart glow** (2026-11-13): the effect with its preset `neon contours`,
     *   and the shape preset `heart glow`; every preset gains a switched-off `"contourLines"`
     *   block and the slot in its order. Checked locally: without the two presets, the block and
     *   the slot, the library hashed to the previous digest exactly.
     * - **Analog error** (2026-11-13): the effect and its preset `analog error`; every preset
     *   gains a switched-off `"analogError"` block and the slot in its order. Checked locally:
     *   without the preset, the block and the slot, the library hashed to the previous digest
     *   exactly.
     * - **Stress relief** (2026-11-11): the effect and its preset `flaking fresco`; paint strokes
     *   gain brushGrowth and flattenBy. Checked locally: without the preset, the block, the two
     *   keys and the slot, the library hashed to the previous digest exactly.
     * - **Oil study repainted** (2026-11-11): the paint box grows to 32 colours with pure tube
     *   colours (a bright red came out orange without them), brush 14 and two passes. Checked
     *   locally: the library without `oil study` hashes the same before and after.
     * - **Oil study re-tuned** (2026-11-11): finer brush, three passes and a 24-colour paint box as
     *   its palette override. Checked locally: the library without `oil study` hashes the same
     *   before and after.
     * - **Paint strokes** (2026-11-11): the effect and its preset `oil study`; every preset gains
     *   a switched-off `"paintStrokes"` block and the slot in its order. Checked locally: without
     *   the preset, the block and the slot, the library hashed to the previous digest exactly.
     * - **Shape shifter bands** (2026-11-11): bands gain a colour, the block gains perBandColor,
     *   rotationJitter and crispEdges; presets `custom bayer` and `red hearts`. Checked locally:
     *   without the two and the four keys, the library hashed to the previous digest exactly.
     * - **Shape shifter** (2026-11-10): five presets in the new render mode (`bubble grid`,
     *   `star field`, `cross stitch`, `ring halftone`, `turning stars`); every preset gains a
     *   `"shapeShifter"` block and two disabled tracks. Checked locally: without the five, the
     *   block and the tracks, the library hashed to the previous digest exactly.
     * - **Neo glow reveal** (2026-11-10): neo glow gains `reveal` (one key per block) and
     *   `matrix reveal` switches it on. Checked locally: with reveal off and the key stripped, the
     *   library hashed to the previous digest exactly.
     * - **Neo glow rain** (2026-11-10): neo glow gains runs, vary, falloff, head, gamma and mirror
     *   (every preset's block grows by six keys); `floating lights` and `matrix reveal` re-tuned
     *   from the tutorial videos. Checked in CI: with the two rebuilt as they were and the six
     *   keys stripped from each neoGlow block, the library hashed to the previous digest exactly.
     * - **Neo glow + five presets** (2026-11-10): `triad tube`, `floating lights`, `diagonal
     *   drift`, `silver halide`, `matrix reveal`; every preset gains a switched-off `"neoGlow"`
     *   block, the slot in its order and one disabled track. Checked in CI: without the five names
     *   and with the rest stripped, the library hashed to the previous digest exactly.
     * - **Light orbs** (2026-11-10): every preset gains a switched-off `"lightOrbs"` block and one
     *   more disabled track. Checked in CI: with both stripped the library hashed to the previous
     *   digest exactly.
     * - **Grain kind** (2026-11-10): every post-processing block gains `"grainKind": "UNIFORM"`.
     *   Checked in CI: with it stripped the library hashed to the previous digest exactly.
     * - **Temporal angle** (2026-11-10): every temporal block gains `"angle": 45` and every
     *   preset one more disabled track. Checked in CI: with both stripped the library hashed to
     *   the previous digest exactly.
     * - **`phosphor relief`, `drifting orbs`, `tube glyphs`** (2026-11-10), the two Studio AAA
     *   tutorial looks plus a glyph partner. Checked in CI: the library without these three
     *   names hashed to the previous digest exactly.
     * - **Orb Offset / Orb Direction** (2026-11-10): two new animation targets, so every preset
     *   carries two more *disabled* tracks. Checked in CI by stripping them again: the library then
     *   hashed to the previous digest exactly, and none of the new tracks is switched on.
     * - "frutiger aero" joined the library. Checked locally: without it, the library hashed to
     *   the previous digest exactly.
     * - **Flow ASCII** (2026-11-11): the mode, its `"flowAscii"` block in every preset, and the
     *   presets `flow ascii`, `ascii fur` and `moonlit ascii`. Checked locally: without the three
     *   and the block, the library hashed to the previous digest exactly.
     * - Flow ASCII gained `"liftDarks"`, and `ascii fur` sets it to 40. Checked locally: without
     *   the three flow presets and the block, the library still hashed to the digest before them.
     * - `terminal hologram`, `y2k chrome` and `vhs night` joined the library. Checked locally:
     *   without the three, the library hashed to the previous digest exactly.
     * - `terminal hologram` and `y2k chrome` were calmed after a look on the device (less glow, no
     *   tearing, dark areas left empty). Checked locally: without them and `vhs night`, the
     *   library still hashed to the digest before the three.
     * - `mcbling`, `vaporwave` and `synthwave` joined, and `y2k chrome` lost its glow and the white
     *   band in the middle of its palette. Checked locally: without the six style presets since
     *   flow ASCII, the library still hashed to the digest before them.
     * - `y2k chrome` got its mirror band back, above the midtones, with a faint glow; `mcbling`
     *   glows less. Same local check as above.
     * - `old web`, `dreamcore` and `holo foil` joined. Checked locally: without them the library
     *   hashed to the previous digest.
     * - `dreamcore` got less haze and glow: under light handed over from Flaresmith it washed out.
     *   Checked locally: every other preset hashes as before.
     * - `analog film`, `cyberpunk rain` and `ps1 horror` joined, and `holo foil` ends in pale
     *   pink instead of white. Checked locally: every other preset hashes as before.
     * - Layers gained `asIs`, off by default, and the encoding writes defaults: every preset with
     *   layers now carries the field. No preset's look changed; the library source is untouched.
     * - `backrooms` joined. Checked locally: without it the library hashed to the previous digest.
     * - `game boy camera` and `akahana` joined. Checked locally: without them the library hashed
     *   to the previous digest.
     * - **Oscilloscope** (2026-11-12): the mode, its `"oscilloscope"` block in every preset, and
     *   the presets `oscilloscope`, `amber scope` and `pulsar`. No older preset's look changed.
     * - `analog horror` and `giallo` joined. Checked locally: without them the library hashed to
     *   the previous digest.
     * - `weirdcore`, `found footage` and `poolrooms` joined. Checked locally: without them the
     *   library hashed to the previous digest.
     * - The oscilloscope gained `"motion"`, written into every preset, and the moving presets
     *   `scope sweep`, `scope drift`, `scope wave`, `holo tilt`, `dead channel`, `night watch`
     *   and `strip light hum` joined. No older preset's look changed.
     * - `strip light hum` flickers at uneven moments instead of in time. Only that preset changed.
     * - **Reveal** (2026-11-14): every preset gains a `"reveal"` block at its defaults and one
     *   more disabled track. Checked locally: with both stripped the library hashed to the
     *   previous digest exactly.
     * - **Print effects** (2026-11-14): cyanotype, blueprint, honeycomb screen, petrol sheen and
     *   crumpled print. Every preset gains their five switched-off blocks and five more entries
     *   in its order. Checked locally: with those stripped the library hashed to the previous
     *   digest exactly.
     * - `cyanotype`, `technical drawing`, `hex screen`, `crumpled flyer` and `oil slick` joined, one
     *   for each print effect. Checked locally: without them the library hashed to the previous
     *   digest.
     * - **Woodcut** (2026-12-03): ten presets, each woodcut style on paper and as embers. Checked
     *   locally: without them the library hashed to the previous digest exactly.
     * - `white line cut` and its ember twin went to cell size 1 and line spacing 6, to keep the
     *   fine edges of the approved draft. Only those two presets changed.
     * - `dark fantasy`, `alien core` and `indie sleaze` (2026-12-03) joined, each the Glyphsmith
     *   half of a Flaresmith look of the same name. Only inserted: no other preset changed.
     * - **Halation** (2026-12-03): every preset gains a switched-off `"halation"` block and
     *   `effect.halation` in its order, after the glow. Checked locally: with both stripped the
     *   library hashed to the previous digest exactly. `night film` joined to show it.
     * - **Gradient map** (2026-12-03): the same again for `"gradientMap"` and
     *   `effect.gradient-map` (after tint); stripped, the library hashed to the halation digest
     *   exactly. `dusk gradient` joined to show it.
     * - **Infrared** (2026-12-03): `infrared` inserted before `dusk gradient`, the half of a
     *   Flaresmith look of the same name. Only inserted: no other preset changed.
     * - **Instant frame** (2026-12-03): every preset gains a switched-off `"instantFrame"` block
     *   and `effect.instant-frame` at the end of its order. Stripped, the library hashed to the
     *   infrared digest exactly. `instant film` and `instant print` (the same, framed) joined.
     *
     * If this fails, do the diff. A hash pasted in from the failure message is a test that has
     * been switched off, and the thing it was switched off for is a preset that quietly renders
     * differently.
     */
    private val digest = "2288b6761c1b80bfeee8d8b0c369b1ad793e2bf311ce8cabbb4d3b99a54fa9f7"

    @Test
    fun `the shipped library is exactly the library that shipped`() {
        assertEquals(
            fingerprint,
            presets.joinToString("\n") {
                "${it.name}|${it.category}|${it.params.renderMode.name}|${it.params.ditherMode.name}"
            },
        )
    }

    /**
     * Schema 4 gave palettes a wire id. A preset still carrying the bare one would work —
     * [Palettes.byId] reads either — which is exactly why it needs saying out loud: a missed
     * write site produces a file with two spellings of one identity and no symptom at all.
     */
    @Test
    fun `every shipped preset names its palette the way the format spells it`() {
        (presets + presets.flatMap { it.params.layers }.map { Preset(it.name, it.params) })
            .forEach { preset ->
                assertTrue(
                    "${preset.name} carries the bare palette id '${preset.params.paletteId}'",
                    preset.params.paletteId.startsWith("palette."),
                )
            }
    }

    @Test
    fun `the library ships the same settings it shipped`() {
        val hashed = MessageDigest.getInstance("SHA-256")
            .digest(PresetSchema.encode(presets).toByteArray())
            .joinToString("") { "%02x".format(it) }

        assertEquals("the encoded library is not what it was", digest, hashed)
    }

    /** Counted separately from the fingerprint so a miscount says so in one number. */
    @Test
    fun `the library is the size it was`() {
        assertEquals("built-in presets", 174, presets.size)
        assertEquals("curated presets", 168, curated.size)
        assertEquals("bench presets", 6, lab.size)
    }

    /**
     * The store hands back the shipped library and nothing else of its own.
     *
     * `reset()` and an empty `load()` both return [PresetLibrary.builtIns] directly, so what a
     * reset restores is this list — which the two tests above pin entry by entry and parameter
     * by parameter. The store needs a `Context` and cannot be built in a JVM test; what is
     * checkable here is that there is exactly one definition of "fresh" and it is this one.
     */
    @Test
    fun `nothing but the library defines what a reset restores`() {
        assertEquals(PresetLibrary.builtIns, presets)
    }

    @Test
    fun `no two presets share a name`() {
        val duplicates = presets.groupBy { it.name }.filterValues { it.size > 1 }.keys
        assertTrue("these names appear twice: $duplicates", duplicates.isEmpty())
    }

    /** The name is the identity — it is what a save overwrites and what an import matches on. */
    @Test
    fun `every preset has a name worth showing`() {
        presets.forEach { preset ->
            assertTrue("a preset in ${preset.category} has a blank name", preset.name.isNotBlank())
            assertEquals("'${preset.name}' has stray whitespace", preset.name.trim(), preset.name)
        }
    }

    // --- what the library is -----------------------------------------------------------

    /**
     * The distribution the product direction asks for: a dithering application whose library
     * looks like one, with Glyph Art present as a clearly named minority.
     *
     * Stated as a share rather than a count so that adding presets cannot quietly tip it —
     * which is exactly how the library ended up 100 % glyph art before this round.
     */
    @Test
    fun `the curated library is pixel dither first`() {
        val pixel = curated.count { it.params.renderMode == RenderMode.PurePixel }
        val glyph = curated.count { it.params.renderMode == RenderMode.GlyphMatrix }
        // Shape shifter is a third, small shelf: neither a dither nor glyphs, and kept from
        // crowding either of them.
        val shapes = curated.count { it.params.renderMode == RenderMode.ShapeShifter }
        // Flow ASCII is a fourth, smaller still.
        val flow = curated.count { it.params.renderMode == RenderMode.FlowAscii }
        // The oscilloscope is a fifth, and as small.
        val scope = curated.count { it.params.renderMode == RenderMode.Oscilloscope }

        assertEquals("every curated preset is one of the five", curated.size, pixel + glyph + shapes + flow + scope)
        assertTrue("$scope of ${curated.size} presets are oscilloscope, which is over 10 %", scope * 10 <= curated.size)
        assertTrue("$flow of ${curated.size} presets are flow ascii, which is over 10 %", flow * 10 <= curated.size)
        assertTrue("$shapes of ${curated.size} presets are shape shifter, which is over 10 %", shapes * 10 <= curated.size)
        assertTrue(
            "$pixel of ${curated.size} presets are pixel dithers, which is not 80-92 %",
            pixel * 100 >= curated.size * 80 && pixel * 100 <= curated.size * 92,
        )
        // Counted with flow ASCII since the library passed 140: both are the shelf of characters,
        // and it is that shelf which has to stay a visible minority, not one of its two modes.
        val characters = glyph + flow
        assertTrue(
            "$characters of ${curated.size} presets are made of characters, which is not 8-20 %",
            characters * 100 >= curated.size * 8 && characters * 100 <= curated.size * 20,
        )
    }

    /**
     * A general-purpose preset is a pixel dither. Glyph Art is reached through its own shelf,
     * and the two renders that are drawn — shape shifter and the oscilloscope — sit together
     * under Geometry.
     */
    @Test
    fun `every general preset is a pixel dither`() {
        val drawn = setOf(RenderMode.ShapeShifter, RenderMode.Oscilloscope)
        val shapes = curated.filter { it.params.renderMode in drawn }
        shapes.forEach { assertEquals("${it.name} is a drawn preset", PresetStore.CATEGORY_GEOMETRY, it.category) }
        (curated - glyphArt.toSet() - shapes.toSet()).forEach { preset ->
            assertEquals(
                "${preset.name} is filed under ${preset.category} but renders as glyph art",
                RenderMode.PurePixel,
                preset.params.renderMode,
            )
        }
    }

    @Test
    fun `every glyph art preset asks for glyph art`() {
        assertTrue("the glyph art shelf is empty", glyphArt.isNotEmpty())
        // Flow ASCII is filed here too: its characters leave the grid, but they are characters,
        // and this is the shelf someone looks on for them.
        val characters = setOf(RenderMode.GlyphMatrix, RenderMode.FlowAscii)
        glyphArt.forEach { preset ->
            assertTrue(
                "${preset.name} sits on the glyph shelf without asking for characters",
                preset.params.renderMode in characters,
            )
        }
    }

    /**
     * The mode has to be *stored*, not inherited.
     *
     * A preset that says nothing about its mode is read back as the field default, which is
     * Glyph Art and must stay Glyph Art for the sake of files written before the field
     * existed. So a shipped pixel preset that leaned on the default would ship as glyph art
     * the moment it went through the file. This reads the bytes rather than the object.
     */
    @Test
    fun `every preset names its render mode on disk`() {
        val entries = Json.parseToJsonElement(PresetSchema.encode(presets))
            .jsonObject["presets"]!!.jsonArray

        assertEquals(presets.size, entries.size)
        entries.forEach { entry ->
            val name = entry.jsonObject["name"]?.jsonPrimitive?.content
            val mode = entry.jsonObject["params"]?.jsonObject?.get("renderMode")?.jsonPrimitive?.content
            assertTrue("$name writes no render mode at all", mode != null)
            assertTrue("$name writes '$mode', which is not a render id", mode!!.startsWith("render."))
        }
    }

    /** A layer is a whole second set of settings, and it needs the mode named just as much. */
    @Test
    fun `every layer inside a preset names its mode too`() {
        presets.flatMap { preset -> preset.params.layers.map { preset.name to it } }
            .forEach { (name, layer) ->
                assertEquals(
                    "the layer '${layer.name}' in $name does not ask for pixel dithering",
                    RenderMode.PurePixel,
                    layer.params.renderMode,
                )
                assertTrue(
                    "the layer '${layer.name}' in $name wants a palette that does not exist",
                    Palettes.all.any { it.id == PaletteProvider.bareIdOf(layer.params.paletteId) },
                )
            }
    }

    // --- the bench ---------------------------------------------------------------------

    /**
     * The comparison presets are a bench, not a look, so they are kept off the curated
     * shelves and out of the distribution above.
     */
    @Test
    fun `lab presets stand apart from the curated library`() {
        assertTrue("there are no lab presets", lab.isNotEmpty())
        lab.forEach { preset ->
            assertEquals(PresetStore.CATEGORY_LAB, preset.category)
            assertEquals(
                "${preset.name} compares algorithms, so it should do it in pixel dither",
                RenderMode.PurePixel,
                preset.params.renderMode,
            )
        }
        assertTrue(
            "a lab preset leaked onto a curated shelf",
            curated.none { it.category == PresetStore.CATEGORY_LAB },
        )
    }

    /**
     * A comparison is only a comparison if the algorithm is the only thing that differs.
     * Anything else varying means the difference you are looking at might not be the kernel.
     */
    @Test
    fun `lab presets differ only in the algorithm`() {
        val normalised = lab.map { it.params.copy(ditherMode = DitherMode.NONE) }.toSet()

        assertEquals("the bench varies more than the algorithm: $normalised", 1, normalised.size)
        assertEquals(
            "two bench entries run the same algorithm",
            lab.size,
            lab.map { it.params.ditherMode }.toSet().size,
        )
    }

    /** The shelf is named after the mechanism, so the mechanism has to be what is on it. */
    @Test
    fun `the ordered shelf holds ordered matrices`() {
        val ordered = curated.filter { it.category == PresetStore.CATEGORY_ORDERED }

        assertTrue("the ordered shelf is empty", ordered.isNotEmpty())
        ordered.forEach { preset ->
            assertEquals(
                "${preset.name} is on the ordered shelf running ${preset.params.ditherMode}",
                DitherCategory.ORDERED,
                preset.params.ditherMode.category,
            )
        }
    }

    @Test
    fun `the error diffusion shelf holds error diffusion`() {
        val diffusion = curated.filter { it.category == PresetStore.CATEGORY_DIFFUSION }

        assertTrue("the diffusion shelf is empty", diffusion.isNotEmpty())
        diffusion.forEach { preset ->
            assertTrue(
                "${preset.name} is on the diffusion shelf running ${preset.params.ditherMode}",
                preset.params.ditherMode.category in
                    setOf(DitherCategory.ERROR_DIFFUSION, DitherCategory.GLITCH),
            )
        }
    }

    // --- what a user already has -------------------------------------------------------

    /**
     * The shelves this round retired still have to be listed.
     *
     * A category is a stored string. Presets saved before this round carry the old words, and
     * a category the picker does not know about sorts to the bottom under a heading of its
     * own — so dropping the constants would scatter someone's saved library rather than
     * simply renaming a heading.
     */
    @Test
    fun `the categories presets were saved under are still known`() {
        listOf(
            PresetStore.CATEGORY_DITHER,
            PresetStore.CATEGORY_INK,
            PresetStore.CATEGORY_HEAVY,
            PresetStore.CATEGORY_SIGNATURE,
            PresetStore.CATEGORY_CLASSIC,
            PresetStore.CATEGORY_PRINT,
            PresetStore.CATEGORY_MOTION,
            PresetStore.CATEGORY_GEOMETRY,
            PresetStore.CATEGORY_CUSTOM,
        ).forEach { category ->
            assertTrue("$category is no longer a category the picker draws", category in PresetStore.categories)
        }
    }

    /**
     * The new library must not reach into a file somebody already has. A stored preset decodes
     * to exactly itself — same name, same shelf, same settings — whatever ships alongside it.
     */
    @Test
    fun `a stored preset is untouched by the shipped library`() {
        val stored = """
            {"schemaVersion":2,"presets":[{"name":"mine","category":"HEAVY","favourite":true,
              "params":{"renderMode":"GlyphMatrix","ditherMode":"ATKINSON","cellSize":7}}]}
        """.trimIndent()

        val preset = PresetSchema.decode(stored).single()

        assertEquals("mine", preset.name)
        assertEquals(PresetStore.CATEGORY_HEAVY, preset.category)
        assertEquals(RenderMode.GlyphMatrix, preset.params.renderMode)
        assertEquals(DitherMode.ATKINSON, preset.params.ditherMode)
        assertEquals(7, preset.params.cellSize)
        assertTrue(preset.favourite)
    }

    /**
     * What a reset restores.
     *
     * `reset()` deletes the stored file and hands back [PresetLibrary.builtIns], so the library
     * it produces is exactly this list — the store itself needs a `Context` and cannot be
     * built in a JVM test. What is checkable here is that the list a reset hands back is the
     * whole shipped library: both halves of it, and every shelf, which the tests above pin
     * one by one.
     */
    @Test
    fun `a reset hands back the whole shipped library`() {
        assertEquals(presets, curated + lab)
        assertTrue("the curated library is empty", curated.isNotEmpty())
        assertTrue("the bench is missing from the shipped library", lab.isNotEmpty())
    }

    /** A preset filed under a category the picker does not draw is a preset nobody can find. */
    @Test
    fun `every preset lands in a category the picker knows`() {
        presets.forEach { preset ->
            assertTrue(
                "${preset.name} is filed under ${preset.category}",
                preset.category in PresetStore.categories,
            )
        }
    }

    /** Referencing a palette or character set that does not exist fails silently at runtime. */
    @Test
    fun `every preset points at something that exists`() {
        presets.forEach { preset ->
            assertTrue(
                "${preset.name} wants the palette '${preset.params.paletteId}'",
                Palettes.all.any { it.id == PaletteProvider.bareIdOf(preset.params.paletteId) },
            )
            assertTrue(
                "${preset.name} wants the set '${preset.params.charSetId}'",
                CharacterSets.all.any { it.id == preset.params.charSetId },
            )
        }
    }

    /**
     * Every curated shelf has to hold something: an empty category draws a header over
     * nothing.
     *
     * Checked against [PresetStore.curatedCategories] rather than the full list, because that
     * list also carries the shelves this round retired. Those are deliberately empty of
     * shipped presets and exist only so that presets somebody saved under them still sort
     * where their owner filed them.
     */
    @Test
    fun `every curated category has at least one preset`() {
        PresetStore.curatedCategories.forEach { category ->
            assertTrue("$category is empty", curated.any { it.category == category })
        }
    }

    // --- motion --------------------------------------------------------------------

    private val motion = presets.filter { it.category == PresetStore.CATEGORY_MOTION }

    /** The category's whole promise is that applying one and pressing play is enough. */
    @Test
    fun `every motion preset arrives with its animation switched on`() {
        assertTrue("there are no motion presets", motion.isNotEmpty())
        motion.forEach { preset ->
            assertTrue("${preset.name} is not animated", preset.params.animation.enabled)
            // A track or a segment: either is what the animator itself counts as moving.
            assertTrue(
                "${preset.name} has no track or segment aimed at anything",
                preset.params.animation.tracks.any { it.enabled } || preset.params.animation.segments.isNotEmpty(),
            )
        }
    }

    @Test
    fun `motion presets run long enough to read as motion`() {
        motion.forEach { preset ->
            assertTrue("${preset.name} has ${preset.params.animation.frames} frames", preset.params.animation.frames >= 24)
        }
    }

    /**
     * A track that ends somewhere other than where it began leaves a visible jump at the loop
     * seam. A non-closing curve is therefore allowed only on a target whose range joins up —
     * an angle, or a modulation phase — and only when it sweeps the whole of it.
     */
    @Test
    fun `every animated track either closes or wraps`() {
        motion.forEach { preset ->
            preset.params.animation.tracks.filter { it.enabled }.forEach { track ->
                if (track.curve.seamless) return@forEach
                assertTrue(
                    "${preset.name} runs a non-closing curve on ${track.target}, which does not wrap",
                    track.target.cyclic,
                )
                assertEquals(
                    "${preset.name} does not sweep the whole of ${track.target}",
                    track.target.min,
                    minOf(track.from, track.to),
                )
                assertEquals(
                    "${preset.name} does not sweep the whole of ${track.target}",
                    track.target.max,
                    maxOf(track.from, track.to),
                )
            }
        }
    }

    /** The point of this round: the new styles have to actually be reachable from a preset. */
    @Test
    fun `the styles added in this round are represented`() {
        val used = presets.map { it.params.ditherMode }.toSet()
        listOf(
            DitherMode.CROSSHATCH, DitherMode.STIPPLING, DitherMode.TOPOGRAPHY,
            DitherMode.LOW_POLY, DitherMode.CAMO, DitherMode.HEXA_POLY,
            DitherMode.OSTROMOUKHOV, DitherMode.SHIAU_FAN, DitherMode.DOT_DIFFUSION,
            DitherMode.PRINT_PATTERN, DitherMode.VORTEX, DitherMode.GLITCH,
            DitherMode.VORTEX_DIFFUSION, DitherMode.CONTRAST_AWARE_Y,
        ).forEach { mode ->
            assertTrue("nothing ships using ${mode.name}", mode in used)
        }
    }

    // --- what they actually produce ----------------------------------------------------

    /**
     * The pixel path, run for real.
     *
     * Sample, quantise and paint are plain Kotlin, so a preset can be rendered here instead of
     * being taken on trust. This is the closest thing to a thumbnail a JVM test can produce,
     * and it catches the two failures that matter: a preset that comes out blank, and two
     * presets that come out the same.
     *
     * The effect chain is deliberately *not* run. Several passes rotate or scale through
     * `android.graphics.Bitmap`, which unit tests do not have — so the chain is compared as
     * settings instead, below.
     */
    private val side = 320

    /**
     * A gradient, colour, a hard edge and some fine detail.
     *
     * The detail is what makes this worth rendering against: a style that flattens an area
     * and one that averages it are the same picture on a smooth ramp, and only tell each
     * other apart where there is something inside the cell to lose.
     */
    private val source = IntArray(side * side) { i ->
        val x = i % side
        val y = i / side
        val disc = if ((x - 205) * (x - 205) + (y - 115) * (y - 115) < 4000) 90 else 0
        val bars = if ((x / 5 + y / 9) % 2 == 0) 40 else 0
        val r = (x * 255 / side + disc).coerceAtMost(255)
        val g = (y * 255 / side + bars).coerceAtMost(255)
        val b = ((x + y) * 255 / (2 * side) + disc - bars).coerceIn(0, 255)
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun render(params: RenderSettings): Pixels {
        val cell = params.cellSize.coerceAtLeast(1)
        val grid = CellSampler.sample(source, side, side, params, cell, cell)
        val indexed = QuantisePass.run(params, grid, PixelDitherRenderer.levelsFor(params))
        return PixelDitherRenderer.render(indexed, params, cell)
    }

    private val pixelPresets get() = presets.filter { it.params.renderMode == RenderMode.PurePixel }

    /** A preset that renders one flat colour is a preset that went wrong quietly. */
    @Test
    fun `every pixel preset renders something with structure in it`() {
        pixelPresets.forEach { preset ->
            val out = render(preset.params)

            assertTrue(
                "${preset.name} renders ${out.width}x${out.height}, which is nothing",
                out.width > 0 && out.height > 0,
            )
            assertTrue(
                "${preset.name} renders one flat colour",
                out.data.toHashSet().size > 1,
            )
        }
    }

    /** Same settings, same picture. A preset nobody can reproduce is not a preset. */
    @Test
    fun `a preset renders the same image twice`() {
        pixelPresets.forEach { preset ->
            assertTrue(
                "${preset.name} renders differently on a second run",
                render(preset.params).data.contentEquals(render(preset.params).data),
            )
        }
    }

    /**
     * The point of curation: on the same picture, no two presets come out alike.
     *
     * Compared as rendered pixels rather than as settings, because two different settings can
     * still produce the same image — which is what "differs only by a slider" looks like from
     * the outside. Two presets are allowed to share a base render only if what they stack on
     * top of it differs, which is the case the effect-led presets are.
     */
    @Test
    fun `no two presets render the same picture`() {
        pixelPresets.groupBy { render(it.params).data.contentHashCode() }
            .filterValues { it.size > 1 }
            .forEach { (_, sharing) ->
                assertEquals(
                    "${sharing.map { it.name }} render the same picture and stack the same effects",
                    sharing.size,
                    sharing.map { it.params.effects }.toSet().size,
                )
            }
    }

    /** A palette preset with no palette colour mode is a setting that does nothing. */
    @Test
    fun `presets naming a palette actually use one`() {
        presets.filter { it.params.colorMode == ColorMode.PALETTE }.forEach { preset ->
            assertTrue(
                "${preset.name} is in palette mode with under two stops",
                Palettes.byId(preset.params.paletteId).colors.size >= 2,
            )
        }
    }

    /**
     * Every pass in the chain has to be shown off by at least one shipped preset.
     *
     * An effect nobody can find is an effect nobody uses: the panel lists twelve-odd collapsed
     * sections, and the realistic way anyone meets a new one is by applying a preset that already
     * uses it. This is what pins the four presets that came with the newer passes.
     */
    @Test
    fun `every effect is used by at least one shipped preset`() {
        val used = PresetLibrary.builtIns
            .flatMap { preset -> EffectId.entries.filter { preset.params.effects.enabledOf(it) } }
            .toSet()

        val unused = EffectId.entries.filterNot { it in used }
        assertTrue("no preset demonstrates: $unused", unused.isEmpty())
    }
}
