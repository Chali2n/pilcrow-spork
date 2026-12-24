// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.ui.components

import android.net.Uri
import com.pilcrowmd.repository.ExplorerEntry
import com.pilcrowmd.repository.ExplorerRoot
import com.pilcrowmd.storage.FavoriteSet
import com.pilcrowmd.storage.fileKey
import com.pilcrowmd.viewmodel.ExplorerUiState
import com.pilcrowmd.viewmodel.FolderMessage
import com.pilcrowmd.viewmodel.FolderRowUi
import com.pilcrowmd.viewmodel.NewNoteState
import com.pilcrowmd.viewmodel.PanelFavoriteRow
import com.pilcrowmd.viewmodel.PanelFolderUi
import com.pilcrowmd.viewmodel.PanelRecentRow

/**
 * What the file panel shows besides the selected tab (S8-A142). Every default is the empty panel, so
 * a caller passes only what it has.
 */
data class FilePanelState(
    val recentRows: List<PanelRecentRow> = emptyList(),
    val favoriteUris: FavoriteSet = FavoriteSet.EMPTY,
    /** S8-A142 T6: the Favorites tab, newest added first. */
    val favoriteRows: List<PanelFavoriteRow> = emptyList(),
    /** M-115, as on Welcome: a restore is in flight, so nothing may open or create a document. */
    val isLoading: Boolean = false,
    val loadErrorMessage: String? = null,
    /** S8-A148 T13, as on Welcome: the last file was not reopened because its last open never finished. */
    val notReopenedMessage: String? = null,
    val showRatingCard: Boolean = false,
    val showUpdateNote: Boolean = false,
    /** S8-A143 T7: the My folders tab, in the order added. */
    val folderRows: List<FolderRowUi> = emptyList(),
    /** S8-A143 T7: each folder's note count, once counted; a folder with none shows without it. */
    val folderCounts: Map<Uri, Int> = emptyMap(),
    /** S8-A143 T7: a refused folder pick (already listed, not a folder, no access), shown, then cleared. */
    val folderMessage: FolderMessage? = null,
    /** S8-A143 T8: the folder open in My folders, at the level shown; null: the list of folders. */
    val openFolder: PanelFolderUi? = null,
    /** S8-A143 T8: the open folder's name, for the path bar while its listing is not in yet. */
    val openFolderName: String? = null,
    /** S8-A143 T9: the open folder's grant includes write, so + makes a new file in it. */
    val openFolderWritable: Boolean = false,
    /** S8-A143 T9: the New file here dialog is up, and where its file stands. */
    val newFileOpen: Boolean = false,
    val newNote: NewNoteState = NewNoteState.Idle,
    /** S8-A152: the swipe hint has never been shown; it shows once a list (S8-A154: any tab) has a row. */
    val swipeHintPending: Boolean = false,
    /** "Now" for the rows' relative times; fixed in tests and goldens. */
    val nowMillis: Long = System.currentTimeMillis(),
    /** Stage 1c: the Explorer tab's listing and access state. */
    val explorer: ExplorerUiState = ExplorerUiState(),
    /** Stage 1c: the Explorer's "Create note here" dialog is up. */
    val explorerNewFileOpen: Boolean = false,
    /** Stage 1c: the open document, highlighted in the Explorer listing when it is a path file. */
    val openDocumentUri: Uri? = null,
)

/** What the file panel's rows, menus and sheets ask the caller to do (S8-A142). */
data class FilePanelActions(
    val onOpenSettings: () -> Unit = {},
    val onOpenRecent: (Uri) -> Unit = {},
    val onRemoveRecent: (Uri) -> Unit = {},
    val onAddFavorite: (Uri, String) -> Unit = { _, _ -> },
    val onRemoveFavorite: (Uri) -> Unit = {},
    val onNewFile: () -> Unit = {},
    val onOpenFile: () -> Unit = {},
    val onOpenAnyFile: () -> Unit = {},
    val onRatingNotNow: () -> Unit = {},
    val onRatingRate: () -> Unit = {},
    val onDismissUpdateNote: () -> Unit = {},
    /** S8-A143 T7: My folders. */
    val onOpenFolder: (Uri) -> Unit = {},
    val onAddFolder: () -> Unit = {},
    val onRemoveFolder: (Uri) -> Unit = {},
    val onFindFolderAgain: (Uri) -> Unit = {},
    val onFolderMessageShown: () -> Unit = {},
    /** S8-A143 T8: inside a folder. */
    val onOpenSubfolder: (String) -> Unit = {},
    val onFolderUp: () -> Unit = {},
    val onOpenNote: (Uri) -> Unit = {},
    val onFindOpenFolderAgain: () -> Unit = {},
    val onRemoveOpenFolder: () -> Unit = {},
    /** S8-A143 T9: New file here. */
    val onNewFileHere: () -> Unit = {},
    val onCreateNote: (String) -> Unit = {},
    val onNewNoteEdited: () -> Unit = {},
    val onNewFileDismiss: () -> Unit = {},
    /** S8-A152: the swipe hint has shown; never again. */
    val onSwipeHintShown: () -> Unit = {},
    /** Stage 1c: the Explorer tab. */
    val onExplorerRequestAccess: () -> Unit = {},
    val onExplorerToggleHidden: (Boolean) -> Unit = {},
    val onExplorerOpenRoot: (ExplorerRoot) -> Unit = {},
    val onExplorerOpenQuick: (String) -> Unit = {},
    val onExplorerOpenFolder: (ExplorerEntry) -> Unit = {},
    val onExplorerUp: () -> Unit = {},
    val onExplorerBreadcrumb: (Int) -> Unit = {},
    val onExplorerOpenFile: (Uri) -> Unit = {},
    val onExplorerCreateNote: () -> Unit = {},
    val onCreateExplorerNote: (String) -> Unit = {},
    val onExplorerNewNoteEdited: () -> Unit = {},
    val onExplorerNewFileDismiss: () -> Unit = {},
)

/**
 * S8-A152: when the file [uri] names was last opened, from the Recent list, matched by file ([fileKey]) so
 * a note's tree URI finds the picker's document URI of the same file; null when it is not there.
 */
internal fun FilePanelState.lastOpenedOf(uri: Uri): Long? {
    val key = fileKey(uri)
    return recentRows.firstOrNull { fileKey(it.uri) == key }?.lastOpened
}
