package org.phioster.glyphsmith

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.content.IntentCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.phioster.glyphsmith.ui.GlyphsmithScreen
import org.phioster.glyphsmith.ui.theme.GlyphsmithTheme
import org.phioster.glyphsmith.ui.theme.Term

class MainActivity : ComponentActivity() {

    private val model: GlyphsmithViewModel by viewModels()

    private companion object {
        const val EXTRA_BASE = "org.phioster.glyphsmith.extra.BASE"

        /** The frames of a loop, when the picture shared is light that moves. */
        const val EXTRA_FRAMES = "org.phioster.glyphsmith.extra.FRAMES"

        /** How long that loop lasts, in milliseconds. */
        const val EXTRA_LOOP_MS = "org.phioster.glyphsmith.extra.LOOP_MS"

        /** The base comes coloured by the sender and is to be shown as it is. */
        const val EXTRA_AS_SENT = "org.phioster.glyphsmith.extra.AS_SENT"

        /** The picture is finished, light and all: open it as the picture, so a look renders the whole of it. */
        const val EXTRA_WHOLE = "org.phioster.glyphsmith.extra.WHOLE"
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    /** Takes a picture another app shared. */
    private fun receive(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) ?: return
        // A sender that knows Glyphsmith may name the picture its layer belongs on.
        val base = IntentCompat.getParcelableExtra(intent, EXTRA_BASE, Uri::class.java)
        val frames = IntentCompat.getParcelableArrayListExtra(intent, EXTRA_FRAMES, Uri::class.java).orEmpty()
        model.receiveShared(
            uri, base, frames, intent.getIntExtra(EXTRA_LOOP_MS, 0), intent.getBooleanExtra(EXTRA_AS_SENT, false),
            whole = intent.getBooleanExtra(EXTRA_WHOLE, false),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not after a rotation: the intent is still there then, and would be taken twice.
        if (savedInstanceState == null) receive(intent)
        setContent {
            GlyphsmithTheme {
                val viewModel: GlyphsmithViewModel = viewModel()
                val state by viewModel.state.collectAsStateWithLifecycle()

                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Term.Background)
                        .safeDrawingPadding(),
                ) {
                    GlyphsmithScreen(
                        state = state,
                        onParamsChange = viewModel::updateParams,
                        onPickImage = viewModel::loadImage,
                        onPickVideo = viewModel::loadVideo,
                        onCapture = viewModel::loadCapture,
                        onStartLive = {
                            // The camera is bound to the activity's lifecycle, so flipping
                            // it later needs the same owner rather than a new one.
                            viewModel.rememberLiveOwner(this@MainActivity)
                            viewModel.startLive(this@MainActivity)
                        },
                        onStopLive = viewModel::stopLive,
                        onFreezeLive = viewModel::freezeLive,
                        onFlipCamera = viewModel::flipCamera,
                        onPreviewPosition = viewModel::setPreviewPosition,
                        onFormatChange = viewModel::setExportFormat,
                        onExportPng = viewModel::exportImage,
                        onExportTxt = viewModel::exportText,
                        onExportSvg = viewModel::exportSvg,
                        onExportPixelSvg = viewModel::exportPixelSvg,
                        onExportHtml = viewModel::exportHtml,
                        onExportAnsi = viewModel::exportAnsi,
                        onRunBatch = viewModel::runBatch,
                        onExtractPalette = viewModel::extractPalette,
                        onCopy = viewModel::copyText,
                        onShareImage = viewModel::shareImage,
                        onShareText = viewModel::shareText,
                        onApplyPreset = viewModel::applyPreset,
                        onSavePreset = viewModel::savePreset,
                        onDeletePreset = viewModel::deletePreset,
                        onExportPresets = viewModel::exportPresets,
                        onImportPresets = viewModel::importPresets,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onPlayAnimation = viewModel::playAnimation,
                        onStopAnimation = viewModel::stopAnimation,
                        onExportGif = viewModel::exportGif,
                        onExportMp4 = viewModel::exportMp4,
                        themeId = state.themeId,
                        onThemeChange = viewModel::setTheme,
                        onAutoOrderRamp = viewModel::autoOrderRamp,
                        onToggleFavourite = viewModel::toggleFavourite,
                        onRandomise = viewModel::randomise,
                        onResetPresets = viewModel::resetPresets,
                        onExportPalette = viewModel::exportPalette,
                        onImportPalette = viewModel::importPalette,
                        onExportShapeSet = viewModel::exportShapeSet,
                        onImportShapeSet = viewModel::importShapeSet,
                        onKeepShapeSet = { viewModel.keepShapeSet(it) },
                        onKeepPalette = { viewModel.keepPalette(it) },
                        onExportGradient = { viewModel.exportGradient(it) },
                        onMoveLayer = viewModel::moveLayer,
                        onMoveLayerEnd = viewModel::endMoveLayer,
                        onForgetShapeSet = viewModel::forgetShapeSet,
                        onApplyPalette = viewModel::applyPalette,
                        onForgetPalette = viewModel::forgetPalette,
                        onImportScreen = viewModel::importScreen,
                        onPreviewQualityChange = viewModel::setPreviewQuality,
                        onPlaybackQualityChange = viewModel::setPlaybackQuality,
                        onToggleFavouritePalette = viewModel::toggleFavouritePalette,
                        onToggleFavouriteStyle = viewModel::toggleFavouriteStyle,
                        onLoopedChange = viewModel::setLooped,
                        onEditLayer = viewModel::setEditLayer,
                        onAddLayerPicture = viewModel::addLayerPicture,
                        onCompactPreviewChange = viewModel::setCompactPreview,
                        onScrubbing = viewModel::setScrubbing,
                    )
                }
            }
        }
    }
}
