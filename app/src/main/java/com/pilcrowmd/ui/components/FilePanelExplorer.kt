// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pilcrowmd.R
import com.pilcrowmd.repository.ExplorerEntry
import com.pilcrowmd.repository.ExplorerRoot
import com.pilcrowmd.repository.isOpenableName
import com.pilcrowmd.ui.theme.mdColors
import com.pilcrowmd.viewmodel.EXPLORER_QUICK_FOLDERS
import com.pilcrowmd.viewmodel.ExplorerUiState
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Stage 1c: the Explorer tab. Without All-files access it explains why the tab needs it and offers
 * one button to open the grant screen (the other tabs stay as they were). With access it shows the
 * storage roots and quick folders, then one folder's listing: folders first, then files, with the
 * open document highlighted. Hidden files are left out until "Show hidden files" is on; private
 * Android folders show their own unreadable message, never an empty folder.
 */
@Composable
internal fun ExplorerTab(
    state: FilePanelState,
    actions: FilePanelActions,
    clearance: Dp,
    openDocumentUri: Uri?,
    modifier: Modifier = Modifier,
) {
    val explorer = state.explorer
    if (!explorer.accessGranted) {
        ExplorerAccessNeeded(onRequestAccess = actions.onExplorerRequestAccess, modifier = modifier)
        return
    }
    val openPath = openDocumentUri?.takeIf { it.scheme == "file" }?.path
    Column(modifier = modifier) {
        if (explorer.place != null) {
            ExplorerPathBar(explorer = explorer, actions = actions)
            ExplorerHiddenToggle(showHidden = explorer.showHidden, onToggle = actions.onExplorerToggleHidden)
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                explorer.place == null -> ExplorerRoots(explorer = explorer, actions = actions)
                explorer.loading && explorer.rows.isEmpty() &&
                    !explorer.unreadable && !explorer.missing && !explorer.empty -> LoadingItem()
                explorer.unreadable -> ExplorerNotice(stringResource(R.string.explorer_unreadable), Modifier.align(Alignment.Center))
                explorer.missing -> ExplorerNotice(stringResource(R.string.explorer_missing), Modifier.align(Alignment.Center))
                explorer.empty -> ExplorerNotice(
                    stringResource(R.string.explorer_empty),
                    Modifier.align(Alignment.Center).padding(bottom = clearance),
                )
                else -> ExplorerFileList(
                    rows = explorer.rows,
                    actions = actions,
                    clearance = clearance,
                    openPath = openPath,
                )
            }
        }
    }
}

@Composable
private fun ExplorerAccessNeeded(onRequestAccess: () -> Unit, modifier: Modifier) {
    val c = mdColors()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.FolderOpen,
            contentDescription = null,
            tint = c.accent,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.explorer_access_title),
            color = c.primaryText,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.explorer_access_body),
            color = c.secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onRequestAccess,
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
        ) {
            Text(stringResource(R.string.explorer_access_button))
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.explorer_access_note),
            color = c.secondaryText,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Up one level, then each breadcrumb segment; the last segment is the current folder. */
@Composable
private fun ExplorerPathBar(explorer: ExplorerUiState, actions: FilePanelActions) {
    val c = mdColors()
    val crumbs = explorer.breadcrumbs
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = actions.onExplorerUp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.file_panel_up),
                    tint = c.primaryText,
                    modifier = Modifier.size(22.dp),
                )
            }
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                crumbs.forEachIndexed { index, name ->
                    if (index > 0) {
                        Text(stringResource(R.string.explorer_path_separator), color = c.secondaryText, fontSize = 14.sp)
                    }
                    val current = index == crumbs.lastIndex
                    Text(
                        text = name,
                        color = if (current) c.primaryText else c.accent,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (current) {
                            Modifier.padding(horizontal = 4.dp).semantics { heading() }
                        } else {
                            Modifier
                                .clickable(role = Role.Button) { actions.onExplorerBreadcrumb(index) }
                                .padding(horizontal = 4.dp, vertical = 8.dp)
                        },
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
        }
        HorizontalDivider(thickness = 1.dp, color = c.secondaryText.copy(alpha = DIVIDER_ALPHA))
    }
}

@Composable
private fun ExplorerHiddenToggle(showHidden: Boolean, onToggle: (Boolean) -> Unit) {
    val c = mdColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.explorer_show_hidden),
            color = c.secondaryText,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = showHidden,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.secondaryText,
                uncheckedTrackColor = c.secondarySurface,
                uncheckedBorderColor = c.border,
            ),
        )
    }
}

@Composable
private fun ExplorerRoots(explorer: ExplorerUiState, actions: FilePanelActions) {
    val primary = explorer.roots.firstOrNull()
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "storage_label") {
            ExplorerSectionLabel(stringResource(R.string.explorer_roots_storage))
        }
        items(explorer.roots, key = { "root:" + it.path }) { root ->
            ExplorerRootRow(root = root, onClick = { actions.onExplorerOpenRoot(root) })
        }
        if (primary != null) {
            item(key = "quick_label") {
                ExplorerSectionLabel(stringResource(R.string.explorer_roots_quick))
            }
            items(EXPLORER_QUICK_FOLDERS, key = { "quick:" + it }) { name ->
                PanelRow(
                    icon = Icons.Outlined.Folder,
                    name = name,
                    secondLine = "",
                    onClick = { actions.onExplorerOpenQuick(name) },
                    menu = null,
                    moreButton = false,
                )
            }
        }
    }
}

@Composable
private fun ExplorerRootRow(root: ExplorerRoot, onClick: () -> Unit) {
    PanelRow(
        icon = Icons.Outlined.FolderOpen,
        name = root.name,
        secondLine = if (root.removable) stringResource(R.string.explorer_removable) else "",
        onClick = onClick,
        menu = null,
        moreButton = false,
    )
}

@Composable
private fun ExplorerSectionLabel(text: String) {
    val locale = Locale.getDefault()
    Text(
        text = text.uppercase(locale),
        color = mdColors().secondaryText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
    )
}

@Composable
private fun ExplorerFileList(
    rows: List<ExplorerEntry>,
    actions: FilePanelActions,
    clearance: Dp,
    openPath: String?,
) {
    val c = mdColors()
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = clearance)) {
        items(rows, key = { it.path }) { row ->
            if (row.isFolder) {
                PanelRow(
                    icon = Icons.Outlined.Folder,
                    name = row.name,
                    secondLine = "",
                    onClick = { actions.onExplorerOpenFolder(row) },
                    menu = null,
                    moreButton = false,
                )
            } else {
                val openable = isOpenableName(row.name)
                val open = row.path == openPath
                PanelRow(
                    icon = Icons.Outlined.Description,
                    name = row.name,
                    secondLine = explorerFileSecondLine(row),
                    onClick = if (openable) ({ actions.onExplorerOpenFile(Uri.fromFile(File(row.path))) }) else null,
                    menu = null,
                    dimmed = !openable,
                    moreButton = false,
                    modifier = Modifier.background(if (open) c.secondarySurface else c.primaryBackground),
                )
            }
        }
    }
}

@Composable
private fun ExplorerNotice(text: String, modifier: Modifier) {
    Text(
        text = text,
        color = mdColors().secondaryText,
        fontSize = 16.sp,
        textAlign = TextAlign.Center,
        modifier = modifier.padding(start = 32.dp, end = 32.dp),
    )
}

/** "1.4 MB · Dec 22, 2026": size and modified date, either left out when the file system gives none. */
@Composable
private fun explorerFileSecondLine(entry: ExplorerEntry): String {
    val parts = buildList {
        entry.size?.let { add(formatFileSize(it)) }
        entry.lastModified?.let { add(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(it))) }
    }
    return parts.joinToString(" · ")
}

/** Short file size: bytes, or one decimal in KB/MB/GB (1024 steps). */
internal fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(Locale.getDefault(), "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
