// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.repository

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Stage 1c: the Explorer's direct-path listing, private-folder and create-note rules. */
@RunWith(RobolectricTestRunner::class)
class PathExplorerRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var root: File
    private lateinit var repo: LocalPathExplorerRepository

    @Before
    fun setup() {
        root = tempFolder.newFolder("sdcard")
        repo = LocalPathExplorerRepository(ApplicationProvider.getApplicationContext<Application>(), root)
    }

    @Test
    fun `roots lists the shared-storage root as Internal storage`() {
        val roots = repo.roots()
        assertEquals(1, roots.size)
        assertEquals(root.absolutePath, roots.single().path)
        assertEquals("Internal storage", roots.single().name)
        assertFalse(roots.single().removable)
    }

    @Test
    fun `folders come first then files, each in natural order`() {
        File(root, "b.md").writeText("b")
        File(root, "a10.md").writeText("a10")
        File(root, "a2.md").writeText("a2")
        File(root, "Zeta").mkdir()
        File(root, "Alpha").mkdir()

        val listed = repo.list(root.absolutePath, showHidden = false) as ExplorerListing.Listed
        assertEquals(
            listOf("Alpha", "Zeta", "a2.md", "a10.md", "b.md"),
            listed.entries.map { it.name },
        )
        assertEquals(listOf(true, true, false, false, false), listed.entries.map { it.isFolder })
        assertTrue("files carry a size", listed.entries.first { it.name == "b.md" }.size == 1L)
    }

    @Test
    fun `hidden entries are left out until Show hidden is on`() {
        File(root, ".hidden.md").writeText("h")
        File(root, ".obsidian").mkdir()
        File(root, "shown.md").writeText("s")

        val hiddenOff = repo.list(root.absolutePath, showHidden = false) as ExplorerListing.Listed
        assertEquals(listOf("shown.md"), hiddenOff.entries.map { it.name })

        val hiddenOn = repo.list(root.absolutePath, showHidden = true) as ExplorerListing.Listed
        assertEquals(listOf(".obsidian", ".hidden.md", "shown.md"), hiddenOn.entries.map { it.name })
    }

    @Test
    fun `an empty folder is Listed empty, distinct from a missing one`() {
        val empty = File(root, "Empty").apply { mkdir() }
        assertEquals(ExplorerListing.Listed(emptyList()), repo.list(empty.absolutePath, showHidden = false))
        assertEquals(ExplorerListing.Missing, repo.list(File(root, "Gone").absolutePath, showHidden = false))
    }

    @Test
    fun `Android data and obb folders and everything below them are Unreadable`() {
        val data = File(root, "Android/data/com.example.app/files").apply { mkdirs() }
        val obb = File(root, "Android/obb").apply { mkdir() }
        val android = File(root, "Android").apply { mkdir() }

        assertEquals(ExplorerListing.Unreadable, repo.list(data.absolutePath, showHidden = false))
        assertEquals(ExplorerListing.Unreadable, repo.list(File(root, "Android/data").absolutePath, showHidden = false))
        assertEquals(ExplorerListing.Unreadable, repo.list(obb.absolutePath, showHidden = false))
        // The Android folder itself is listed; only its private children are shut.
        val listed = repo.list(android.absolutePath, showHidden = false) as ExplorerListing.Listed
        assertEquals(listOf("data", "obb"), listed.entries.map { it.name })
    }

    @Test
    fun `createNote makes the file, refuses a taken name in any capitalisation and bad folders`() {
        val created = repo.createNote(root.absolutePath, "New note.md")
        assertTrue(created is NewNoteResult.Created)
        val file = File(root, "New note.md")
        assertTrue(file.isFile)
        assertEquals(file.absolutePath, (created as NewNoteResult.Created).uri.path)

        assertEquals(NewNoteResult.NameTaken, repo.createNote(root.absolutePath, "new NOTE.md"))
        assertEquals(NewNoteResult.ReadOnly, repo.createNote(File(root, "absent").absolutePath, "x.md"))
        assertEquals(NewNoteResult.ReadOnly, repo.createNote(File(root, "Android/data").apply { mkdirs() }.absolutePath, "x.md"))
    }

    @Test
    fun `markdown and plain-text names open and other files stay muted`() {
        assertTrue(repo.isOpenable("note.md"))
        assertTrue(repo.isOpenable("NOTE.MD"))
        assertTrue(repo.isOpenable("note.markdown"))
        assertTrue(repo.isOpenable("note.txt"))
        assertFalse(repo.isOpenable("photo.png"))
        assertFalse(repo.isOpenable("archive.zip"))
        assertFalse(repo.isOpenable(".md"))
    }
}
