// SPDX-License-Identifier: GPL-3.0-or-later
// Desktop's cards name Material Symbols; these are the Compose icons for them.

package com.velmora.stepbyte.velmora.wrapped.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.ui.graphics.vector.ImageVector

fun wrappedIcon(name: String): ImageVector =
  when (name) {
    "local_fire_department" -> Icons.Rounded.LocalFireDepartment
    "schedule" -> Icons.Rounded.Schedule
    "music_note" -> Icons.Rounded.MusicNote
    "artist" -> Icons.Rounded.Mic
    "movie" -> Icons.Rounded.Movie
    "check_circle" -> Icons.Rounded.CheckCircle
    "live_tv" -> Icons.Rounded.LiveTv
    "theaters" -> Icons.Rounded.Theaters
    "download_done" -> Icons.Rounded.DownloadDone
    "repeat" -> Icons.Rounded.Repeat
    "bedtime" -> Icons.Rounded.Bedtime
    else -> Icons.Rounded.AutoAwesome
  }
