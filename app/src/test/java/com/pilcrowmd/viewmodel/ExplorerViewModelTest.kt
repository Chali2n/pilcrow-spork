// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.viewmodel

import android.net.Uri
import com.pilcrowmd.domain.folders.NewNoteName
import com.pilcrowmd.repository.ExplorerEntry
import com.pilcrowmd.repository.ExplorerListing
import com.pilcrowmd.repository.ExplorerRepository
import com.pilcrowmd.repository.ExplorerRoot
import com.pilcrowmd.repository.NewNoteResult
import com.pilcrowmd.testing.MainDispatcherSuite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.experimental.categories.Category
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Stage 1c: the Explorer tab's one-folder-at-a-time listing, navigation and note creation. */
@Category(MainDispatcherSuite::class)
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExplorerViewModelTest {

    private class FakeExplorer(
        private val listings: Map<String, ExplorerListing>,
        private val createResults: Map<String, NewNoteResult> = emptyMap(),
        val roots: List<ExplorerRoot> = listOf(ExplorerRoot("/sdcard", "Internal storage")),
    ) : ExplorerRepository {
        val listed = mutableListOf<Pair<String, Boolean>>()
        override fun roots(): List<ExplorerRoot> = roots
        override fun list(directory: String, showHidden: Boolean): ExplorerListing {
            listed += directory to showHidden
            return listings[directory] ?: ExplorerListing.Missing
        }
        override fun createNote(directory: String, fileName: String): NewNoteResult =
            createResults["$directory/$fileName"] ?: NewNoteResult.Failed
        override fun isOpenable(name: String): Boolean = name.endsWith(".md")
    }

    private val root = ExplorerRoot("/sdcard", "Internal storage")
    private val docs = ExplorerEntry("/sdcard/Documents", "Documents", isFolder = true)
    private val note = ExplorerEntry("/sdcard/Documents/a.md", "a.md", isFolder = false, size = 3L, lastModified = 100L)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `access not granted shows the explanation and lists nothing`() = runBlocking {
        val repo = FakeExplorer(emptyMap())
        val vm = ExplorerViewModel(repo) { false }
        vm.refreshAccess()
        assertFalse(vm.state.value.accessGranted)
        assertTrue(repo.listed.isEmpty())

        val granted = AtomicBoolean(true)
        val vm2 = ExplorerViewModel(repo) { granted.get() }
        vm2.refreshAccess()
        assertTrue(vm2.state.value.accessGranted)
        assertEquals(listOf(root), vm2.state.value.roots)
    }

    @Test
    fun `refreshAccess re-lists the current folder when access returns`() = runBlocking {
        val granted = AtomicBoolean(true)
        val repo = FakeExplorer(
            mapOf(
                "/sdcard" to ExplorerListing.Listed(listOf(docs)),
                "/sdcard/Documents" to ExplorerListing.Listed(listOf(note)),
            ),
        )
        val vm = ExplorerViewModel(repo) { granted.get() }
        vm.refreshAccess()
        vm.openRoot(root)
        withTimeout(5_000) { vm.state.first { it.rows == listOf(note) } }

        granted.set(false)
        vm.refreshAccess()
        assertFalse(vm.state.value.accessGranted)
        assertTrue(vm.state.value.rows.isEmpty())

        granted.set(true)
        vm.refreshAccess()
        withTimeout(5_000) { vm.state.first { it.accessGranted && it.rows == listOf(note) } }
        assertEquals("still in Documents after the grant returns", listOf("Documents"), vm.state.value.breadcrumbs)
    }

    @Test
    fun `opening a root, folder, quick entry, breadcrumb and up move the place and list it`() = runBlocking {
        val repo = FakeExplorer(
            mapOf(
                "/sdcard" to ExplorerListing.Listed(listOf(docs)),
                "/sdcard/Documents" to ExplorerListing.Listed(listOf(note)),
                "/sdcard/Downloads" to ExplorerListing.Listed(emptyList()),
                "/sdcard/Documents/Notes" to ExplorerListing.Listed(emptyList()),
            ),
        )
        val vm = ExplorerViewModel(repo) { true }
        vm.refreshAccess()
        assertTrue(vm.state.value.atRoots)

        vm.openRoot(root)
        withTimeout(5_000) { vm.state.first { it.rows == listOf(docs) } }
        assertEquals(listOf("Internal storage"), vm.state.value.breadcrumbs)

        vm.openFolder(docs)
        withTimeout(5_000) { vm.state.first { it.place?.path == listOf("Documents") } }
        assertEquals(listOf("Internal storage", "Documents"), vm.state.value.breadcrumbs)

        vm.openFolder(ExplorerEntry("/sdcard/Documents/Notes", "Notes", isFolder = true))
        withTimeout(5_000) { vm.state.first { it.place?.path == listOf("Documents", "Notes") } }

        vm.jumpTo(1) // the Documents breadcrumb: keep the first segment
        withTimeout(5_000) { vm.state.first { it.place?.path == listOf("Documents") } }

        assertTrue(vm.up())
        withTimeout(5_000) { vm.state.first { it.place?.path == emptyList<String>() } }
        assertTrue("a root folder still goes up to the roots view", vm.up())
        withTimeout(5_000) { vm.state.first { it.atRoots } }
        assertFalse("roots view has nothing above it", vm.up())

        vm.openQuick("Downloads")
        withTimeout(5_000) { vm.state.first { it.place?.path == listOf("Downloads") && it.empty } }
        assertEquals("an empty folder is empty, not unreadable", false, vm.state.value.unreadable)
    }

    @Test
    fun `unreadable and missing folders keep distinct states`() = runBlocking {
        val repo = FakeExplorer(
            mapOf(
                "/sdcard" to ExplorerListing.Listed(listOf(docs)),
                "/sdcard/Documents" to ExplorerListing.Unreadable,
            ),
        )
        val vm = ExplorerViewModel(repo) { true }
        vm.refreshAccess()
        vm.openRoot(root)
        vm.openFolder(docs)
        withTimeout(5_000) { vm.state.first { it.unreadable } }
        assertFalse(vm.state.value.empty)
        assertFalse(vm.state.value.missing)

        vm.openQuick("Nope")
        withTimeout(5_000) { vm.state.first { it.missing } }
        assertFalse(vm.state.value.unreadable)
        assertFalse(vm.state.value.empty)
    }

    @Test
    fun `show hidden asks the repository again`() = runBlocking {
        val repo = FakeExplorer(mapOf("/sdcard" to ExplorerListing.Listed(emptyList())))
        val vm = ExplorerViewModel(repo) { true }
        vm.refreshAccess()
        vm.openRoot(root)
        withTimeout(5_000) { vm.state.first { it.place != null && !it.loading } }
        vm.setShowHidden(true)
        withTimeout(5_000) { vm.state.first { it.showHidden && repo.listed.size == 2 } }
        assertEquals(listOf("/sdcard" to false, "/sdcard" to true), repo.listed)
    }

    @Test
    fun `createNote adds the md extension and publishes each outcome`() = runBlocking {
        val target = File("/sdcard/Documents/My note.md")
        val repo = FakeExplorer(
            listings = mapOf(
                "/sdcard" to ExplorerListing.Listed(listOf(docs)),
                "/sdcard/Documents" to ExplorerListing.Listed(listOf(note)),
            ),
            createResults = mapOf(
                "/sdcard/Documents/${NewNoteName.fileName("My note")}" to NewNoteResult.Created(Uri.fromFile(target)),
                "/sdcard/Documents/taken.md" to NewNoteResult.NameTaken,
            ),
        )
        val vm = ExplorerViewModel(repo) { true }
        vm.refreshAccess()
        vm.openRoot(root)
        vm.openFolder(docs)
        withTimeout(5_000) { vm.state.first { it.rows == listOf(note) } }

        vm.createNote("My note")
        val created = withTimeout(5_000) { vm.state.first { it.newNote is NewNoteState.Created } }
        assertEquals(Uri.fromFile(target), (created.newNote as NewNoteState.Created).uri)
        vm.newNoteHandled()
        assertEquals(NewNoteState.Idle, vm.state.value.newNote)

        vm.createNote("taken")
        withTimeout(5_000) { vm.state.first { it.newNote == NewNoteState.NameTaken } }
        vm.newNoteHandled()

        vm.createNote("bad/name")
        assertEquals("a name NewNoteName rejects does nothing", NewNoteState.Idle, vm.state.value.newNote)
    }
}
