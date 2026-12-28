// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv3 or any later version

package org.citra.citra_emu.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.appcompat.app.AlertDialog
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import org.citra.citra_emu.R

/** Strengthens existing focus backgrounds on TV without changing control shapes. */
object TvFocusIndicator {
    private fun isTv(context: Context): Boolean {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
        return mode == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    fun enhanceDialogList(dialog: AlertDialog) {
        if (!isTv(dialog.context)) return
        val list = dialog.listView ?: return
        val original = list.selector ?: ColorDrawable(android.graphics.Color.TRANSPARENT)
        val accent = MaterialColors.getColor(list, R.attr.colorPrimary)
        list.selector = LayerDrawable(
            arrayOf(original, ColorDrawable(ColorUtils.setAlphaComponent(accent, 55)))
        )
    }

    fun register(application: Application) {
        val observers = mutableMapOf<Activity, Indicator>()
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (isTv(activity)) {
                    observers[activity] = Indicator(activity.window.decorView)
                }
            }

            override fun onActivityDestroyed(activity: Activity) {
                observers.remove(activity)?.dispose()
            }

            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        })
    }

    private class Indicator(private val decor: View) :
        ViewTreeObserver.OnGlobalFocusChangeListener,
        ViewTreeObserver.OnWindowFocusChangeListener {
        private var focused: View? = null
        private var restore: (() -> Unit)? = null

        init {
            decor.viewTreeObserver.addOnGlobalFocusChangeListener(this)
            decor.viewTreeObserver.addOnWindowFocusChangeListener(this)
        }

        override fun onGlobalFocusChanged(oldFocus: View?, newFocus: View?) {
            show(if (decor.hasWindowFocus()) newFocus else null)
        }

        override fun onWindowFocusChanged(hasFocus: Boolean) {
            show(if (hasFocus) decor.findFocus() else null)
        }

        private fun show(view: View?) {
            val target = view?.takeIf { it.isShown && it.isEnabled && it.isClickable }
            if (focused === target) return
            restore?.invoke()
            restore = null
            focused = target
            if (target == null) return
            val isListRow = target is ViewGroup &&
                (target.parent is RecyclerView || target.id in aboutRows)
            if (target !is MaterialCardView && !isListRow) return

            val accent = MaterialColors.getColor(target, R.attr.colorPrimary)
            restore = if (target is MaterialCardView) {
                val cardContents: View? = target.findViewById<View>(R.id.card_contents)
                    ?: target.findViewById<View>(R.id.option_layout)
                if (cardContents != null) tintBackground(cardContents, accent)
                else tintCard(target, accent)
            } else {
                tintBackground(target, accent)
            }
        }

        private fun tintCard(card: MaterialCardView, accent: Int): () -> Unit {
            val original: ColorStateList = card.cardBackgroundColor
            val base = original.getColorForState(card.drawableState, original.defaultColor)
            card.setCardBackgroundColor(ColorUtils.blendARGB(base, accent, 0.25f))
            return { card.setCardBackgroundColor(original) }
        }

        private fun tintBackground(view: View, accent: Int): (() -> Unit)? {
            val original: Drawable? = view.background
            val start = view.paddingStart
            val top = view.paddingTop
            val end = view.paddingEnd
            val bottom = view.paddingBottom
            val tint = ColorDrawable(ColorUtils.setAlphaComponent(accent, 55))
            view.background = if (original == null) tint else LayerDrawable(arrayOf(original, tint))
            view.setPaddingRelative(start, top, end, bottom)
            return {
                view.background = original
                view.setPaddingRelative(start, top, end, bottom)
            }
        }

        fun dispose() {
            show(null)
            if (decor.viewTreeObserver.isAlive) {
                decor.viewTreeObserver.removeOnGlobalFocusChangeListener(this)
                decor.viewTreeObserver.removeOnWindowFocusChangeListener(this)
            }
        }
    }

    private val aboutRows = setOf(R.id.button_contributors, R.id.button_licenses, R.id.button_build_hash)
}
