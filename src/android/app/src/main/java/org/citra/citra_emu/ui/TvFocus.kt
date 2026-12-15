// Copyright 2026 Citra Emulator Project / Azahar Emulator Project
// Licensed under GPLv3 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

package org.citra.citra_emu.ui

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window

object TvFocus {
    fun focusFirstIfNeeded(window: Window, root: View) {
        if (window.decorView.findFocus() != null) {
            return
        }
        requestFirstClickable(root)
    }

    fun focusPrimaryControl(window: Window, root: View) {
        if (window.decorView.findFocus()?.isClickable == true) {
            return
        }
        requestFirstClickable(root)
    }

    fun consumeNavigationWithoutFocus(window: Window, root: View, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return false
        }
        if (event.keyCode !in navigationKeys && event.keyCode != KeyEvent.KEYCODE_ENTER) {
            return false
        }
        val focus = window.decorView.findFocus()
        if (focus?.isClickable == true) {
            return false
        }
        return requestFirstClickable(root)
    }

    private fun requestFirstClickable(root: View): Boolean {
        var fallback: View? = null

        fun visit(view: View): Boolean {
            if (!view.isEnabled || view.visibility != View.VISIBLE) {
                return false
            }
            if (view.isFocusable) {
                if (view.isClickable) {
                    if (view.requestFocus()) {
                        return true
                    }
                }
                if (fallback == null) {
                    fallback = view
                }
            }
            if (view is ViewGroup) {
                for (index in 0 until view.childCount) {
                    if (visit(view.getChildAt(index))) {
                        return true
                    }
                }
            }
            return false
        }

        if (visit(root)) {
            return true
        }
        return fallback?.requestFocus() == true
    }

    private val navigationKeys = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_TAB
    )
}
