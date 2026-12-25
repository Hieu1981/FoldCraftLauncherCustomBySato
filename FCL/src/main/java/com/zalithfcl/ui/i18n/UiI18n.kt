package com.zalithfcl.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf

/**
 * Current Compose UI language flag.
 * - `false` (default, `languageIndex == 0`): Tiếng Việt
 * - `true` (`languageIndex == 1`): English
 */
val LocalIsEnglish = compositionLocalOf { false }

/**
 * Non-composable holder synced from `uiPrefs.languageIndex` for toasts, dialogs,
 * and repository callbacks outside composition.
 */
object UiI18n {
    @Volatile
    var isEnglish: Boolean = false

    fun tr(vi: String, en: String): String = if (isEnglish) en else vi
}

/**
 * Returns [en] when English is selected, otherwise [vi].
 */
@Composable
@ReadOnlyComposable
fun tr(vi: String, en: String): String = if (LocalIsEnglish.current) en else vi
