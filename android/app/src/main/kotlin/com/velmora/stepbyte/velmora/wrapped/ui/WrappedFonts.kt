// SPDX-License-Identifier: GPL-3.0-or-later
// The typefaces Wrapped's presets name: "brico" (Bricolage Grotesque), "serif"
// (Instrument Serif), "geist" (Geist) and "mono" (Geist Mono). All OFL.

package com.velmora.stepbyte.velmora.wrapped.ui

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.velmora.stepbyte.R
import com.velmora.stepbyte.velmora.shell.Brand

object WrappedFonts {
  private val cache = HashMap<String, FontFamily>()

  @OptIn(ExperimentalTextApi::class)
  private fun variable(res: Int, weight: Int): FontFamily =
    FontFamily(
      Font(
        resId = res,
        weight = FontWeight(weight),
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
      ),
    )

  /** The family for a preset font key at one weight. */
  fun family(key: String, weight: Int): FontFamily =
    cache.getOrPut("$key:$weight") {
      when (key) {
        "serif" -> Brand.Serif
        "brico" -> variable(R.font.bricolage_grotesque, weight)
        "geist" -> variable(R.font.geist, weight)
        else -> variable(R.font.geist_mono, weight)
      }
    }
}
