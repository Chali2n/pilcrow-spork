// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pilcrowmd.di.AppContainer
import com.pilcrowmd.domain.folders.NewNoteName
import com.pilcrowmd.repository.ExplorerEntry
import com.pilcrowmd.repository.ExplorerListing
import com.pilcrowmd.repository.ExplorerRepository
import com.pilcrowmd.repository.ExplorerRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A storage root plus the folder path below it, in segments relative to the root. */
data class ExplorerPlace(val root: ExplorerRoot, val path: List<String> = emptyList()) {
    /** The folder on disk; the shared-storage root when [path] is empty. */
    val directory: File
        get() = path.fold(File(root.path)) { acc, segment -> File(acc, segment) }

    /** Root name followed by each path segment; the last item is the current folder. */
    val breadcrumbs: List<String>
        get() = listOf(root.name) + path
}

/** Everything the Explorer tab shows. `place == null` is the roots view. */
data class ExplorerUiState(
    val accessGranted: Boolean = false,
    val showHidden: Boolean = false,
    val roots: List<ExplorerRoot> = emptyList(),
    val place: ExplorerPlace? = null,
    val loading: Boolean = false,
    val rows: List<ExplorerEntry> = emptyList(),
    val unreadable: Boolean = false,
    val empty: Boolean = false,
    val missing: Boolean = false,
    val writable: Boolean = false,
    val newNote: NewNoteState = NewNoteState.Idle,
) {
    val breadcrumbs: List<String> get() = place?.breadcrumbs.orEmpty()
    val atRoots: Boolean get() = place == null
}

/** Quick-access folder names under the primary shared-storage root. */
val EXPLORER_QUICK_FOLDERS: List<String> = listOf("Documents", "Downloads")

/**
 * Stage 1c: the Explorer tab. Lists one folder at a time off the main thread, keeps the current
 * place while the panel is closed, and asks again for All-files access when the user returns.
 */
class ExplorerViewModel(
    private val repository: ExplorerRepository,
    private val accessCheck: () -> Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(ExplorerUiState())
    val state: StateFlow<ExplorerUiState> = _state.asStateFlow()

    private var listingJob: Job? = null

    /** Re-checks All-files access; lists again when it is granted. Safe to call on every resume. */
    fun refreshAccess() {
        if (!accessCheck()) {
            listingJob?.cancel()
            _state.update {
                it.copy(
                    accessGranted = false,
                    roots = emptyList(),
                    loading = false,
                    rows = emptyList(),
                    unreadable = false,
                    empty = false,
                    missing = false,
                    writable = false,
                    newNote = NewNoteState.Idle,
                )
            }
            return
        }
        _state.update { it.copy(accessGranted = true) }
        refresh()
    }

    /** Lists the current folder again (or the roots view), keeping the place. */
    fun refresh() {
        val snapshot = _state.value
        if (!snapshot.accessGranted) return
        val place = snapshot.place
        val showHidden = snapshot.showHidden
        listingJob?.cancel()
        listingJob = viewModelScope.launch {
            if (place == null) {
                val roots = withContext(Dispatchers.IO) { repository.roots() }
                _state.update {
                    if (it.place != null) it else it.copy(
                        loading = false,
                        roots = roots,
                        rows = emptyList(),
                        unreadable = false,
                        empty = false,
                        missing = false,
                        writable = false,
                    )
                }
                return@launch
            }
            _state.update { if (it.place == place) it.copy(loading = true) else it }
            val listing = withContext(Dispatchers.IO) {
                repository.list(place.directory.absolutePath, showHidden)
            }
            val writable = withContext(Dispatchers.IO) {
                runCatching { place.directory.canWrite() }.getOrDefault(false)
            }
            _state.update { current ->
                if (current.place != place) return@update current
                when (listing) {
                    is ExplorerListing.Listed -> current.copy(
                        loading = false,
                        rows = listing.entries,
                        unreadable = false,
                        empty = listing.entries.isEmpty(),
                        missing = false,
                        writable = writable,
                    )
                    ExplorerListing.Unreadable -> current.copy(
                        loading = false,
                        rows = emptyList(),
                        unreadable = true,
                        empty = false,
                        missing = false,
                        writable = false,
                    )
                    ExplorerListing.Missing -> current.copy(
                        loading = false,
                        rows = emptyList(),
                        unreadable = false,
                        empty = false,
                        missing = true,
                        writable = false,
                    )
                }
            }
        }
    }

    /** Opens a storage root: its top folder, or the roots view again when it vanished. */
    fun openRoot(root: ExplorerRoot) {
        _state.update { it.copy(place = ExplorerPlace(root, emptyList())) }
        refresh()
    }

    /** Opens Documents or Downloads under the primary root. */
    fun openQuick(name: String) {
        val root = _state.value.roots.firstOrNull() ?: return
        _state.update { it.copy(place = ExplorerPlace(root, listOf(name))) }
        refresh()
    }

    /** Descends into a folder row. Files do nothing here; the screen opens them. */
    fun openFolder(entry: ExplorerEntry) {
        if (!entry.isFolder) return
        val place = _state.value.place ?: return
        _state.update { it.copy(place = place.copy(path = place.path + entry.name)) }
        refresh()
    }

    /** Goes up one level: a folder to its parent, a root folder to the roots view. False at roots. */
    fun up(): Boolean {
        val place = _state.value.place ?: return false
        val next = if (place.path.isEmpty()) null else place.copy(path = place.path.dropLast(1))
        _state.update { it.copy(place = next) }
        refresh()
        return true
    }

    /** Jumps to a breadcrumb: 0 is the root, `n` keeps the first `n` path segments. */
    fun jumpTo(index: Int) {
        val place = _state.value.place ?: return
        val keep = index.coerceIn(0, place.path.size)
        _state.update { it.copy(place = place.copy(path = place.path.take(keep))) }
        refresh()
    }

    fun setShowHidden(show: Boolean) {
        if (_state.value.showHidden == show) return
        _state.update { it.copy(showHidden = show) }
        refresh()
    }

    /** Creates a note here. [typed] is the typed name without the `.md` the listing adds. */
    fun createNote(typed: String) {
        val fileName = NewNoteName.fileName(typed) ?: return
        val place = _state.value.place ?: return
        if (_state.value.newNote == NewNoteState.Creating) return
        _state.update { it.copy(newNote = NewNoteState.Creating) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.createNote(place.directory.absolutePath, fileName)
            }
            val next = when (result) {
                is com.pilcrowmd.repository.NewNoteResult.Created -> NewNoteState.Created(result.uri)
                com.pilcrowmd.repository.NewNoteResult.NameTaken -> NewNoteState.NameTaken
                com.pilcrowmd.repository.NewNoteResult.ReadOnly,
                com.pilcrowmd.repository.NewNoteResult.Failed,
                -> NewNoteState.Failed
            }
            _state.update {
                if (it.place == place) it.copy(newNote = next) else it.copy(newNote = NewNoteState.Idle)
            }
            if (next is NewNoteState.Created) refresh()
        }
    }

    /** Clears a finished result (Created or Failed) once the screen has taken it. */
    fun newNoteHandled() {
        _state.update { if (it.newNote == NewNoteState.Creating) it else it.copy(newNote = NewNoteState.Idle) }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ExplorerViewModel(container.explorerRepository, container.allFilesAccessGranted) as T
        }
    }
}
