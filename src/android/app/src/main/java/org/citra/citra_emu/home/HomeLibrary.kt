package org.citra.citra_emu.home

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.preference.PreferenceManager
import org.citra.citra_emu.R
import org.citra.citra_emu.features.settings.model.CitraSettings
import org.citra.citra_emu.utils.GameHelper
import org.json.JSONObject

internal enum class HomeLibrary(val title: Int, val chooseDirectory: Boolean = false) {
    SETUP(R.string.home_card_setup),
    EMPTY(R.string.home_card_empty, true),
    SCANNING(R.string.home_card_scan),
    READY(R.string.home_card_library),
    UNAVAILABLE(R.string.home_card_unavailable, true);

    companion object {
        @Volatile
        var scanning = false

        fun needsSetup(context: Context): Boolean =
            PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(CitraSettings.PREF_FIRST_APP_LAUNCH, true)

        /** Reads local state without including file names, paths or library contents in the result. */
        fun read(context: Context): HomeLibrary {
            if (needsSetup(context)) return SETUP
            val preferences = PreferenceManager.getDefaultSharedPreferences(context)
            val folder = preferences.getString(GameHelper.KEY_GAME_PATH, null)
            if (!folder.isNullOrEmpty()) {
                val uri = Uri.parse(folder)
                val readable = runCatching {
                    org.citra.citra_emu.utils.FileUtil.treeDocumentFile(uri)?.canRead() == true
                }.getOrDefault(false)
                if (!readable) return UNAVAILABLE
            }
            if (scanning) return SCANNING
            val hasGames = preferences.getStringSet(GameHelper.KEY_GAMES, emptySet()).orEmpty().any {
                runCatching {
                    val game = JSONObject(it)
                    !game.optBoolean("isSystemTitle") || game.optBoolean("isVisibleSystemTitle")
                }.getOrDefault(false)
            }
            return if (hasGames) READY else EMPTY
        }
    }
}
