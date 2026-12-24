// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 pleree

package com.pilcrowmd.repository

import android.net.Uri
import java.io.File

/**
 * Leaves the state a process death mid-commit leaves: the new content staged durably in the WAL,
 * the target truncated. Tests use the production journal and plain File writes, no debug hooks.
 */
internal fun stageCrashedSave(
    walBaseDir: File,
    uri: Uri,
    content: String,
    truncated: File,
    baseline: String? = null,
) {
    PendingSaveJournal(walBaseDir).stage(uri, content.toByteArray(Charsets.UTF_8), baseline)
    truncated.writeBytes(ByteArray(0))
}
