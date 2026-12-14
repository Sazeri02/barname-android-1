package com.barname.prism.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.barname.prism.model.*
import com.barname.prism.ui.panel.Page
import com.barname.prism.ui.panel.PerformanceDock
import com.barname.prism.ui.panel.SoundPanel
import com.barname.prism.ui.panel.StudioHeight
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
    var page by rememberSaveable { mutableStateOf(Page.Voice) }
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

    CompositionLocalProvider(
        LocalHaptics provides haptics,
        LocalLayoutDirection provides if (persian) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(PrismColors.InkDeep).windowInsetsPadding(WindowInsets.safeDrawing)) {
            // On phones the header gives its space to a short, fully playable keyboard.
            // Keep the same PlaySurface instance so held voices survive opening the editor.
            val hideHeader = panelOpen && maxHeight < StudioHeight + 185.dp
            Column(Modifier.fillMaxSize()) {
                if (!hideHeader) TopBar(
                    controller = controller,
                    panelOpen = panelOpen,
                    chordsOpen = chordAnchor != null,
                    onTogglePanel = {
                        if (!panelOpen && page == Page.Sounds) page = Page.Space
                        panelOpen = !panelOpen
                    },
                    onOpenLibrary = { page = Page.Sounds; panelOpen = true },
                    onOpenScale = { scaleOpen = true },
                    onOpenChords = { chordAnchor = it },
                )
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp).clipToBounds()) {
                    PlaySurface(controller, field, Modifier.fillMaxSize(), reducedMotion, showIntro && !reducedMotion)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !field.hasPlayed && !panelOpen && !scaleOpen && chordAnchor == null,
                        enter = fadeIn(tween(500)), exit = fadeOut(tween(180)),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 50.dp),
                    ) {
                        Label(
                            words("Touch to play   ·   Slide up for brightness   ·   Slide across to bend",
                                "برای نواختن لمس کنید   ·   برای روشنی به بالا و برای تغییر زیر و بمی به دو سو بکشید"),
                            Modifier.background(PrismColors.InkDeep.copy(alpha = .86f), RoundedCornerShape(24.dp))
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                            style = PrismType.label, color = PrismColors.Paper,
                        )
                    }
                }
                if (panelOpen) Spacer(Modifier.height(StudioHeight)) else PerformanceDock(controller)
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = panelOpen,
                enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(200)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                SoundPanel(controller, page, onPage = { page = it }, onClose = { panelOpen = false })
            }

            // The last anchor stays put while the popover fades out.
            val lastAnchor = remember { arrayOf(Rect.Zero) }
            chordAnchor?.let { lastAnchor[0] = it }
            androidx.compose.animation.AnimatedVisibility(
                visible = chordAnchor != null,
                enter = fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.96f, transformOrigin = TransformOrigin(0.5f, 0f)),
                exit = fadeOut(tween(140)),
            ) {
                ChordPopover(controller, lastAnchor[0], onClose = { chordAnchor = null })
            }

            androidx.compose.animation.AnimatedVisibility(visible = scaleOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
                ScaleSheet(controller, onClose = { scaleOpen = false })
            }
        }
    }
}
