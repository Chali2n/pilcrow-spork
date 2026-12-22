// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.pilcrowmd.ui.theme.mdColors

/** S8-A144 T10: how many panes the screen shows. */
enum class PanelLayout { ONE_PANE, TWO_PANE }

/** S8-A144 T10: the smallest width, in dp, of a tablet. A phone in landscape stays under it (S24+: 384). */
internal const val TABLET_SMALLEST_WIDTH_DP = 600

/** S8-A144 T10: the width of the file panel beside the document on a tablet. */
internal val PANEL_PANE_WIDTH = 360.dp

/** Stage 1c: the narrower Explorer panel width a phone landscape pins beside the document. */
internal val EXPLORER_PANE_WIDTH = 300.dp

/** Stage 1c: the width of the Explorer drawer on a phone (portrait, or landscape too narrow to pin). */
internal val EXPLORER_DRAWER_WIDTH = 300.dp

/**
 * S8-A144 T11: the narrowest the document may get beside the shown panel: what the widest reader toolbar
 * with the Files button needs, the editor's: 16 padding + 42 Files + 48 mode + 7 x 42 actions = 400 dp
 * (the reader's with the star is 358). Below it the Files button is not offered.
 */
internal val MIN_DOCUMENT_PANE_WIDTH = 400.dp

/** S8-A144 T11: whether a window [widthDp] wide leaves the document its [MIN_DOCUMENT_PANE_WIDTH] beside the panel. */
private fun fitsBesidePanel(widthDp: Int): Boolean = widthDp.dp >= PANEL_PANE_WIDTH + 1.dp + MIN_DOCUMENT_PANE_WIDTH

/** Stage 1c: whether a phone landscape window [widthDp] wide fits the Explorer panel plus the document. */
internal fun fitsExplorerPanel(widthDp: Int): Boolean = widthDp.dp >= EXPLORER_PANE_WIDTH + 1.dp + MIN_DOCUMENT_PANE_WIDTH

/**
 * S8-A144 T10, T11: two panes only with the file panel on and on a tablet ([smallestWidthDp] at least
 * 600): always in landscape, and in portrait only while the reader's Files button has the panel
 * [panelShown], a document is open ([documentOpen]) and the document keeps its [MIN_DOCUMENT_PANE_WIDTH].
 * Without a document a tablet in portrait shows the panel alone, full screen, as a phone does.
 */
@Suppress("LongParameterList") // the window's three sizes, the flag and the two T11 inputs
fun panelLayoutFor(
    enabled: Boolean,
    smallestWidthDp: Int,
    widthDp: Int,
    heightDp: Int,
    panelShown: Boolean = false,
    documentOpen: Boolean = false,
): PanelLayout {
    val tablet = enabled && smallestWidthDp >= TABLET_SMALLEST_WIDTH_DP
    val shownBesideDocument = panelShown && documentOpen && fitsBesidePanel(widthDp)
    if (tablet) {
        return if (widthDp > heightDp || shownBesideDocument) PanelLayout.TWO_PANE else PanelLayout.ONE_PANE
    }
    // Stage 1c: on a phone the Explorer panel pins beside the document in landscape when it fits at
    // its narrower width; everywhere else it is a slide-in drawer and the document fills the screen.
    val pinnedExplorer = enabled && panelShown && documentOpen && widthDp > heightDp && fitsExplorerPanel(widthDp)
    return if (pinnedExplorer) PanelLayout.TWO_PANE else PanelLayout.ONE_PANE
}

/**
 * S8-A144 T11, Stage 1c: whether the reader's toolbar has the Files button. On a phone the button is
 * always offered (it opens the Explorer drawer, or pins it in landscape when it fits). On a tablet it
 * is as upstream: portrait only, and wide enough that the document keeps [MIN_DOCUMENT_PANE_WIDTH]
 * beside the 360 dp panel (761 dp).
 */
fun panelToggleAvailableFor(enabled: Boolean, smallestWidthDp: Int, widthDp: Int, heightDp: Int): Boolean = when {
    !enabled -> false
    smallestWidthDp < TABLET_SMALLEST_WIDTH_DP -> true
    else -> widthDp <= heightDp && fitsBesidePanel(widthDp)
}

/**
 * S8-A144 T11: whether the panel stands beside the document only because the button showed it, so Back
 * may hide it again. In landscape it is always there and Back leaves it.
 */
@Suppress("LongParameterList") // the window's three sizes, the flag and the two inputs of the layout
fun panelHideableFor(
    enabled: Boolean,
    smallestWidthDp: Int,
    widthDp: Int,
    heightDp: Int,
    panelShown: Boolean,
    documentOpen: Boolean,
): Boolean = when {
    !panelShown || !documentOpen -> false
    smallestWidthDp < TABLET_SMALLEST_WIDTH_DP ->
        // Stage 1c: the phone's pinned Explorer panel, only in landscape and wide enough to fit.
        enabled && widthDp > heightDp && fitsExplorerPanel(widthDp)
    else -> panelToggleAvailableFor(enabled, smallestWidthDp, widthDp, heightDp)
}

/**
 * S8-A144 T11: the Files button's state after the document went from [wasOpen] to [isOpen]: it ends only
 * when an open document closes, so the next file opened from the full-screen panel starts with the panel
 * hidden. A file opened from the shown panel replaces the document (never closes it), and a cold restore
 * that has no document yet (open, then closed, never seen) is not a close: the saved state stands.
 */
internal fun panelShownAfter(wasOpen: Boolean, isOpen: Boolean, shown: Boolean): Boolean =
    shown && !(wasOpen && !isOpen)

/** S8-A144 T10: what the panel's New file does. */
internal enum class NewFileAction { IGNORE, ASK_TO_CLOSE, CREATE }

/**
 * S8-A144 T10: the panel's New file over the open document. Nothing while a save is in flight (as the X);
 * over unsaved edits the close prompt, which keeps them safe (Safeguard 1); otherwise the new document.
 */
internal fun newFileAction(saving: Boolean, dirty: Boolean): NewFileAction = when {
    saving -> NewFileAction.IGNORE
    dirty -> NewFileAction.ASK_TO_CLOSE
    else -> NewFileAction.CREATE
}

/** S8-A144 T10, T11: [panelLayoutFor] the window as it is now. */
@Composable
internal fun currentPanelLayout(
    enabled: Boolean,
    panelShown: Boolean = false,
    documentOpen: Boolean = false,
): PanelLayout {
    val configuration = LocalConfiguration.current
    return panelLayoutFor(
        enabled,
        configuration.smallestScreenWidthDp,
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        panelShown,
        documentOpen,
    )
}

/**
 * S8-A144 T11: whether the reader's Files button has the panel shown, kept across the Activity being
 * recreated (a rotation or a process restart). Off at first; [panelShownAfter] resets it when an open
 * document closes.
 */
@Composable
fun rememberPanelShown(): MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }

/** Stage 1c: the panel width beside the document: 300 dp (Explorer) on a phone, 360 dp on a tablet. */
internal fun panelPaneWidthFor(smallestWidthDp: Int): androidx.compose.ui.unit.Dp =
    if (smallestWidthDp < TABLET_SMALLEST_WIDTH_DP) EXPLORER_PANE_WIDTH else PANEL_PANE_WIDTH

/**
 * S8-A144 T10, Stage 1c: the screen's panes. In [PanelLayout.TWO_PANE] the [panel] stands at the left at
 * [panelPaneWidthFor] (360 dp on a tablet, 300 dp for the phone's Explorer), then a 1 dp divider, then
 * [content] takes the rest; otherwise [content] fills the screen and the panel is not composed here (the
 * caller shows it, as it always has). [content] gets the modifier that sizes it and the layout in force.
 * [panelShown] and [documentOpen] are passed to [panelLayoutFor] (T11).
 */
@Suppress("LongParameterList") // the flag, the two T11 inputs and the two slots
@Composable
internal fun PanelScaffold(
    enabled: Boolean,
    panel: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    panelShown: Boolean = false,
    documentOpen: Boolean = false,
    content: @Composable (Modifier, PanelLayout) -> Unit,
) {
    val layout = currentPanelLayout(enabled, panelShown, documentOpen)
    val paneWidth = panelPaneWidthFor(LocalConfiguration.current.smallestScreenWidthDp)
    Row(modifier = modifier) {
        if (layout == PanelLayout.TWO_PANE) {
            panel(Modifier.width(paneWidth).fillMaxHeight())
            Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(mdColors().toolbarBorder))
        }
        content(Modifier.weight(1f).fillMaxHeight(), layout)
    }
}
