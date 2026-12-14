package com.barname.prism.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.barname.prism.model.SynthController
import com.barname.prism.ui.panel.SoundPanel
import com.barname.prism.ui.play.PlayField
import com.barname.prism.ui.play.PlaySurface
import com.barname.prism.ui.theme.PrismColors
import com.barname.prism.ui.theme.PrismType

@Composable
fun PrismApp(
    controller: SynthController,
    field: PlayField,
    reducedMotion: Boolean = false,
    initialPanelOpen: Boolean = false,
    showIntro: Boolean = false,
) {
    var panelOpen by rememberSaveable { mutableStateOf(initialPanelOpen) }
    var scaleOpen by rememberSaveable { mutableStateOf(false) }
    var chordAnchor by remember { mutableStateOf<Rect?>(null) }

    // Back closes whatever is open before it leaves the instrument.
    BackHandler(enabled = panelOpen || scaleOpen || chordAnchor != null) {
        when {
            chordAnchor != null -> chordAnchor = null
            scaleOpen -> scaleOpen = false
            else -> panelOpen = false
        }
    }

    val view = LocalView.current
    val haptics = remember(view, controller) { Haptics(view) { controller.haptics } }

    CompositionLocalProvider(LocalHaptics provides haptics) {
    Box(Modifier.fillMaxSize().background(PrismColors.Ink)) {
        PlaySurface(controller, field, Modifier.fillMaxSize(), reducedMotion, showIntro && !reducedMotion)

        // A soft shade under the toolbar so its controls read over bright lanes.
        Box(
            Modifier
                .fillMaxWidth()
                .height(92.dp)
                .background(Brush.verticalGradient(listOf(PrismColors.InkDeep.copy(alpha = 0.78f), Color.Transparent))),
        )

        AnimatedVisibility(
            visible = !field.hasPlayed && !panelOpen && !scaleOpen && chordAnchor == null,
            enter = fadeIn(tween(600)),
            exit = fadeOut(tween(450)),
            modifier = Modifier.align(Alignment.Center).padding(top = 150.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label(
                    "Touch anywhere to play",
                    style = PrismType.presetName.copy(fontSize = PrismType.presetName.fontSize * 1.15f, textAlign = TextAlign.Center),
                    color = PrismColors.Paper,
                )
                Label(
                    "Slide sideways to bend between notes, up for a brighter tone",
                    style = PrismType.hint.copy(textAlign = TextAlign.Center),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        TopBar(
            controller = controller,
            panelOpen = panelOpen,
            chordsOpen = chordAnchor != null,
            onTogglePanel = { panelOpen = !panelOpen },
            onOpenScale = { scaleOpen = true },
            onOpenChords = { chordAnchor = it },
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
            ),
        )

        AnimatedVisibility(
            visible = panelOpen,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            SoundPanel(controller, onClose = { panelOpen = false })
        }

        // The last anchor stays put while the popover fades out.
        val lastAnchor = remember { arrayOf(Rect.Zero) }
        chordAnchor?.let { lastAnchor[0] = it }
        AnimatedVisibility(
            visible = chordAnchor != null,
            enter = fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.96f, transformOrigin = TransformOrigin(0.5f, 0f)),
            exit = fadeOut(tween(140)),
        ) {
            ChordPopover(controller, lastAnchor[0], onClose = { chordAnchor = null })
        }

        AnimatedVisibility(visible = scaleOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
            ScaleSheet(controller, onClose = { scaleOpen = false })
        }
    }
    }
}
