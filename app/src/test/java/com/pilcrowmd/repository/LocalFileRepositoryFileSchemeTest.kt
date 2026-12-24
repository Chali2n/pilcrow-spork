// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.repository

import android.content.ContentResolver
import android.net.Uri
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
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

/**
 * Stage 1b: the `file://` branch of [LocalFileRepository]. Direct-path documents get the same
 * crash-safe save, fingerprint check, recovery, UTF-8 handling and 20 MiB cap as `content://`
 * documents, without touching the ContentResolver.
 */
@RunWith(RobolectricTestRunner::class)
class LocalFileRepositoryFileSchemeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var resolver: ContentResolver
    private lateinit var walBaseDir: File
    private lateinit var target: File
    private var access = true

    private val uri: Uri get() = Uri.fromFile(target)

    @Before
    fun setup() {
        resolver = mockk(relaxed = false)
        walBaseDir = tempFolder.newFolder("nobackup")
        target = File(tempFolder.root, "Notes/trip.md").apply {
            parentFile!!.mkdirs()
            writeText("# Trip\r\nline two\r\n")
        }
    }

    private fun repo() = LocalFileRepository(resolver, walBaseDir, allFilesAccess = { access })

    private fun pendingFiles(suffix: String): List<File> =
        File(walBaseDir, "pending_saves").listFiles()?.filter { it.name.endsWith(suffix) } ?: emptyList()

    @Test
    fun `reads and saves a direct-path document byte for byte, truncating in place`() = runBlocking {
        val repo = repo()
        val read = repo.readFile(uri).getOrThrow()
        assertTrue(read.isUtf8)
        assertEquals("# Trip\r\nline two\r\n", read.content)

        assertTrue(repo.saveFile(uri, "short\r\n").isSuccess)

        assertEquals("short\r\n", target.readText())
        assertEquals("line ending bytes are preserved", "short\r\n", target.readBytes().toString(Charsets.UTF_8))
        assertTrue("successful save leaves no slot", pendingFiles(".content").isEmpty())
        verify(exactly = 0) { resolver.openFileDescriptor(any(), any()) }
        verify(exactly = 0) { resolver.openInputStream(any()) }
    }

    @Test
    fun `a non-UTF-8 path document is reported as not UTF-8`() = runBlocking {
        val bad = File(tempFolder.root, "Notes/latin1.md")
        bad.writeBytes(byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte())) // "café" in Latin-1

        assertFalse(repo().readFile(Uri.fromFile(bad)).getOrThrow().isUtf8)
    }

    @Test
    fun `a direct-path document over the 20 MiB cap is refused before reading it`() = runBlocking {
        val big = File(tempFolder.root, "Notes/big.md")
        java.io.RandomAccessFile(big, "rw").use { it.setLength(MAX_FILE_BYTES + 1L) }

        val result = repo().readFile(Uri.fromFile(big))

        assertTrue("too large", result.exceptionOrNull() is FileTooLargeException)
        assertTrue("existing file", big.exists())
    }

    @Test
    fun `a missing direct-path document fails to read and to check as Missing`() = runBlocking {
        val missing = Uri.fromFile(File(tempFolder.root, "Notes/gone.md"))

        assertTrue(repo().readFile(missing).isFailure)
        assertEquals(FileCheck.Missing, repo().checkFile(missing))
        assertEquals(StatsAnswer.Gone, fileStatsAnswer(missing))
    }

    @Test
    fun `checkFile, displayName and fileStatsAnswer read File stats`() = runBlocking {
        val repo = repo()

        assertEquals("trip.md", repo.displayName(uri))
        val check = repo.checkFile(uri)
        assertTrue("present", check is FileCheck.Present)
        assertEquals(target.lastModified().takeIf { it > 0 }, (check as FileCheck.Present).lastModified)

        val answer = fileStatsAnswer(uri) as StatsAnswer.Known
        assertEquals(target.length(), answer.stats.size)
        assertEquals(target.lastModified().takeIf { it > 0 }, answer.stats.lastModified)
    }

    @Test
    fun `take and release persistable permission are no-ops for file URIs`() = runBlocking {
        val repo = repo()

        assertTrue(repo.takePersistableUriPermission(uri).isSuccess)
        repo.releasePersistableUriPermission(uri)

        verify(exactly = 0) { resolver.takePersistableUriPermission(any(), any()) }
        verify(exactly = 0) { resolver.releasePersistableUriPermission(any(), any()) }
    }

    @Test
    fun `permission predicates follow All-files access and the path's readability and writability`() {
        val repo = repo()
        assertTrue(repo.hasPersistedPermission(uri))
        assertTrue(repo.hasPersistedWritePermission(uri))

        access = false
        assertFalse(repo.hasPersistedPermission(uri))
        assertFalse(repo.hasPersistedWritePermission(uri))

        access = true
        val missing = Uri.fromFile(File(tempFolder.root, "Notes/gone.md"))
        assertFalse(repo.hasPersistedPermission(missing))
        assertFalse(repo.hasPersistedWritePermission(missing))
    }

    @Test
    fun `a crashed save on a direct-path document is served from the journal and then recovered`() = runBlocking {
        stageCrashedSave(walBaseDir, uri, "FULL CRASHED CONTENT", target, baseline = ByteFingerprint.of("# Trip\r\nline two\r\n"))
        assertEquals("fixture: target truncated", "", target.readText())

        val repo = repo()
        assertEquals("FULL CRASHED CONTENT", repo.readFile(uri).getOrThrow().content)
        assertEquals(1, repo.recoverPendingSaves().getOrThrow())
        assertEquals("FULL CRASHED CONTENT", target.readText())
        assertTrue(pendingFiles(".content").isEmpty())
    }

    @Test
    fun `recovery leaves a direct-path file another app changed and keeps the slot`() = runBlocking {
        stageCrashedSave(walBaseDir, uri, "STAGED", target, baseline = ByteFingerprint.of("# Trip\r\nline two\r\n"))
        target.writeText("OTHER APP")
        val repo = repo()

        assertEquals(0, repo.recoverPendingSaves().getOrThrow())

        assertEquals("OTHER APP", target.readText())
        assertEquals(1, repo.strandedSlots().getOrThrow().size)
    }

    @Test
    fun `a successful save on a direct-path document leaves no pending slot`() = runBlocking {
        val repo = repo()
        assertTrue(repo.saveFile(uri, "NEW").isSuccess)

        assertTrue(pendingFiles(".content").isEmpty())
        assertTrue(pendingFiles(".committing").isEmpty())
        assertEquals("NEW", target.readText())
    }
}
