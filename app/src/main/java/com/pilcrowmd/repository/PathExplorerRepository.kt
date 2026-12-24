// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import com.pilcrowmd.domain.folders.NaturalOrder
import java.io.File
import java.util.Locale

/** One storage volume the Explorer can start from. */
data class ExplorerRoot(val path: String, val name: String, val removable: Boolean = false)

/** One row of a listed directory: folders first, then files, each in natural name order. */
data class ExplorerEntry(
    val path: String,
    val name: String,
    val isFolder: Boolean,
    val size: Long? = null,
    val lastModified: Long? = null,
)

/** What listing one folder found. */
sealed interface ExplorerListing {
    /** Readable: [entries] may be empty, which is a genuinely empty folder. */
    data class Listed(val entries: List<ExplorerEntry>) : ExplorerListing

    /** Android keeps this folder private, or the path cannot be read. */
    data object Unreadable : ExplorerListing

    /** The folder no longer exists. */
    data object Missing : ExplorerListing
}

/** Stage 1: the Explorer's directory listing by direct path. */
interface ExplorerRepository {
    /** The shared-storage root and any mounted removable volumes, primary first. */
    fun roots(): List<ExplorerRoot>

    /** Lists [directory]; hidden entries are left out unless [showHidden]. */
    fun list(directory: String, showHidden: Boolean): ExplorerListing

    /** Creates a new `.md` file called [fileName] in [directory]; never overwrites an existing name. */
    fun createNote(directory: String, fileName: String): NewNoteResult

    /** True for markdown and plain-text names the reader can open; other files stay muted. */
    fun isOpenable(name: String): Boolean
}

/**
 * The Explorer's source of truth: [java.io.File] under shared storage. All-files access is checked
 * by the caller; a missing grant makes the OS calls fail, which [list] reports as unreadable.
 */
class LocalPathExplorerRepository(
    private val context: Context,
    private val primaryRoot: File? = runCatching { Environment.getExternalStorageDirectory() }.getOrNull(),
) : ExplorerRepository {

    override fun roots(): List<ExplorerRoot> {
        val primary = primaryRoot?.takeIf { it.isDirectory } ?: return emptyList()
        val found = LinkedHashMap<String, ExplorerRoot>()
        found[primary.absolutePath] = ExplorerRoot(primary.absolutePath, "Internal storage", removable = false)
        val externalDirs = runCatching { context.getExternalFilesDirs(null) }.getOrNull().orEmpty().filterNotNull()
        for (appDir in externalDirs) {
            val rootPath = volumeRootOf(appDir) ?: continue
            if (rootPath == primary.absolutePath || rootPath in found) continue
            val rootFile = File(rootPath)
            if (!rootFile.isDirectory) continue
            val state = runCatching { Environment.getExternalStorageState(rootFile) }.getOrNull()
            if (state != Environment.MEDIA_MOUNTED) continue
            found[rootPath] = ExplorerRoot(rootPath, volumeName(rootPath) ?: "SD card", removable = true)
        }
        return found.values.toList()
    }

    /** `/storage/1234-ABCD/Android/data/pkg/files` -> `/storage/1234-ABCD`. */
    private fun volumeRootOf(appDir: File): String? {
        val path = appDir.absolutePath
        val marker = File.separator + "Android" + File.separator
        val at = path.indexOf(marker)
        return if (at > 0) path.substring(0, at) else null
    }

    private fun volumeName(path: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val manager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return null
        return runCatching {
            manager.storageVolumes.firstOrNull { it.directory?.absolutePath == path }?.getDescription(context)
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    override fun list(directory: String, showHidden: Boolean): ExplorerListing {
        val dir = File(directory)
        if (isPrivateAndroidDir(dir)) return ExplorerListing.Unreadable
        return try {
            when {
                !dir.exists() -> ExplorerListing.Missing
                !dir.isDirectory -> ExplorerListing.Unreadable
                else -> {
                    val files = dir.listFiles() ?: return ExplorerListing.Unreadable
                    val entries = files.asSequence()
                        .filter { showHidden || !it.name.startsWith(".") }
                        .map { file ->
                            val folder = runCatching { file.isDirectory }.getOrDefault(false)
                            ExplorerEntry(
                                path = file.absolutePath,
                                name = file.name,
                                isFolder = folder,
                                size = if (folder) null else runCatching { file.length() }.getOrNull(),
                                lastModified = runCatching { file.lastModified() }.getOrNull()?.takeIf { it > 0 },
                            )
                        }
                        .sortedWith(
                            compareBy<ExplorerEntry> { !it.isFolder }
                                .thenComparator { a, b -> NaturalOrder.compare(a.name, b.name) },
                        )
                        .toList()
                    ExplorerListing.Listed(entries)
                }
            }
        } catch (_: SecurityException) {
            ExplorerListing.Unreadable
        }
    }

    override fun createNote(directory: String, fileName: String): NewNoteResult {
        val dir = File(directory)
        return try {
            if (isPrivateAndroidDir(dir) || !dir.isDirectory || !dir.canWrite()) return NewNoteResult.ReadOnly
            val exists = dir.listFiles()?.any { it.name.equals(fileName, ignoreCase = true) } == true
            if (exists) return NewNoteResult.NameTaken
            val file = File(dir, fileName)
            if (!file.createNewFile()) return NewNoteResult.NameTaken
            NewNoteResult.Created(Uri.fromFile(file))
        } catch (_: Exception) {
            NewNoteResult.Failed
        }
    }

    override fun isOpenable(name: String): Boolean = isOpenableName(name)

    /** `Android/data`, `Android/obb` and everything below them are private to Android. */
    private fun isPrivateAndroidDir(dir: File): Boolean {
        val parts = dir.absolutePath.split(File.separatorChar).filter { it.isNotEmpty() }
        for (i in 0 until parts.size - 1) {
            val parent = parts[i]
            val child = parts[i + 1]
            if (parent.equals("Android", ignoreCase = true) &&
                (child.equals("data", ignoreCase = true) || child.equals("obb", ignoreCase = true))
            ) {
                return true
            }
        }
        return false
    }
}

/** Markdown/text files open in the reader; other files are shown muted and are not tappable. */
internal fun isOpenableName(name: String): Boolean {
    val lower = name.lowercase(Locale.ROOT)
    return listOf(".md", ".markdown", ".txt").any { lower.endsWith(it) && lower.length > it.length }
}
