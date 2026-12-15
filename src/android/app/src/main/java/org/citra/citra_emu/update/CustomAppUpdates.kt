package org.citra.citra_emu.update

import android.app.Application
import androidx.core.content.FileProvider
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import org.citra.citra_emu.BuildConfig
import org.citra.citra_emu.ui.main.MainActivity

class UpdateFileProvider : FileProvider()

internal object CustomAppUpdates {
    val enabled: Boolean
        get() = BuildConfig.UPDATE_REPOSITORY.isNotEmpty() && BuildConfig.BUILD_TYPE == "release"
    private var checkedThisForeground = false

    fun initialize(application: Application) {
        if (!enabled) return
        UpdatePackage.initialize(application)
        AppUpdater.cleanupInstalled(application)
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                checkedThisForeground = false
            }
        })
    }

    fun onForeground(activity: MainActivity) {
        if (!enabled || checkedThisForeground) return
        checkedThisForeground = true
        check(activity, interactive = false)
    }

    fun check(activity: MainActivity, interactive: Boolean = true) {
        if (!enabled) return
        AppUpdater.checkAndPrompt(activity, activity.lifecycleScope, BuildConfig.UPDATE_REPOSITORY, interactive)
    }
}
