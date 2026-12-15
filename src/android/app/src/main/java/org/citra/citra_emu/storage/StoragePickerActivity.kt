// Copyright 2026 Citra Emulator Project / Azahar Emulator Project
// Licensed under GPLv3 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

package org.citra.citra_emu.storage

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import java.io.File
import org.citra.citra_emu.R
import org.citra.citra_emu.ui.TvFocus

class StoragePickerActivity : Activity() {
    private val multiple get() = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
    private val treeMode get() = intent.action == Intent.ACTION_OPEN_DOCUMENT_TREE
    private val selected = linkedSetOf<File>()

    private lateinit var rootView: LinearLayout
    private lateinit var pathView: TextView
    private lateinit var listView: RecyclerView
    private lateinit var upButton: MaterialButton
    private lateinit var confirmButton: MaterialButton
    private lateinit var adapter: FileAdapter
    private lateinit var currentDirectory: File
    private lateinit var sharedStorage: File
    private lateinit var appStorage: File

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedStorage = Environment.getExternalStorageDirectory().canonicalFile
        appStorage = (getExternalFilesDir(null) ?: filesDir).canonicalFile
        val dataDirectory = File(appStorage, "Azahar").apply { mkdirs() }
        currentDirectory = if (treeMode || !sharedStorage.canRead()) dataDirectory else sharedStorage
        buildView()
        showDirectory(currentDirectory)
    }

    override fun onResume() {
        super.onResume()
        rootView.postDelayed({ focusFirstRow() }, 150)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (TvFocus.consumeNavigationWithoutFocus(window, rootView, event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun buildView() {
        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(24), dp(32), dp(20))
            setBackgroundColor(0xFF101318.toInt())
        }
        setContentView(rootView)

        rootView.addView(TextView(this).apply {
            text = getString(R.string.custom_storage_picker)
            setTextColor(Color.WHITE)
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
        })
        pathView = TextView(this).apply {
            setTextColor(0xFFC4D0E0.toInt())
            textSize = 16f
            setPadding(0, dp(6), 0, dp(14))
        }
        rootView.addView(pathView)

        adapter = FileAdapter()
        listView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@StoragePickerActivity)
            adapter = this@StoragePickerActivity.adapter
        }
        rootView.addView(
            listView,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(14), 0, 0)
        }
        upButton = actionButton(getString(R.string.custom_up)) {
            parentDirectory()?.let(::showDirectory)
        }
        confirmButton = actionButton(getString(R.string.custom_select_folder)) {
            confirmSelection()
        }
        actions.addView(upButton)
        actions.addView(confirmButton)
        rootView.addView(actions)
    }

    private fun showDirectory(directory: File) {
        val canonical = runCatching { directory.canonicalFile }.getOrNull() ?: return
        if (!canBrowse(canonical)) return
        currentDirectory = canonical
        pathView.text = canonical.absolutePath
        upButton.visibility = if (parentDirectory() != null) View.VISIBLE else View.INVISIBLE
        confirmButton.visibility = if (treeMode) View.VISIBLE else View.INVISIBLE
        val entries = canonical.listFiles()
            ?.filter { file ->
                !file.isHidden && (file.isDirectory || !treeMode) &&
                    runCatching { canBrowse(file.canonicalFile) }.getOrDefault(false)
            }
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            .orEmpty()
        adapter.submit(entries)
        updateConfirmation()
        listView.postDelayed({ focusFirstRow(keepCurrent = false) }, 120)
    }

    private fun canBrowse(file: File): Boolean =
        file.canRead() && (file.toPath().startsWith(sharedStorage.toPath()) ||
            file.toPath().startsWith(appStorage.toPath()))

    private fun parentDirectory(): File? = when (currentDirectory) {
        sharedStorage -> null
        appStorage -> sharedStorage.takeIf { it.canRead() }
        else -> currentDirectory.parentFile?.takeIf(::canBrowse)
    }

    private fun open(file: File) {
        if (file.isDirectory) {
            showDirectory(file)
            return
        }
        if (multiple) {
            if (!selected.add(file)) {
                selected.remove(file)
            }
            adapter.notifyDataSetChanged()
            updateConfirmation()
        } else {
            returnSelection(listOf(file))
        }
    }

    private fun confirmSelection() {
        if (treeMode) {
            returnSelection(listOf(currentDirectory))
        } else if (selected.isNotEmpty()) {
            returnSelection(selected.toList())
        }
    }

    private fun returnSelection(files: List<File>) {
        val uris = files.map(Uri::fromFile)
        val result = Intent().apply {
            setPackage(packageName)
            data = uris.first()
            if (uris.size > 1) {
                clipData = ClipData.newRawUri("files", uris.first()).apply {
                    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                }
            }
        }
        setResult(RESULT_OK, result)
        finish()
    }

    private fun updateConfirmation() {
        if (treeMode) {
            confirmButton.text = getString(R.string.custom_select_folder)
        } else if (selected.isNotEmpty()) {
            confirmButton.visibility = View.VISIBLE
            confirmButton.text = getString(R.string.custom_done_count, selected.size)
        } else {
            confirmButton.visibility = View.INVISIBLE
        }
    }

    private fun focusFirstRow(keepCurrent: Boolean = true) {
        if (keepCurrent && currentFocus?.isClickable == true) return
        if (listView.getChildAt(0)?.requestFocus() == true) return
        if (confirmButton.isShown && confirmButton.requestFocus()) return
        upButton.requestFocus()
    }

    private fun actionButton(label: String, action: () -> Unit) = MaterialButton(this).apply {
        text = label
        isAllCaps = false
        isFocusable = true
        isFocusableInTouchMode = true
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(12) }
    }

    private inner class FileAdapter : RecyclerView.Adapter<FileHolder>() {
        private var files: List<File> = emptyList()

        fun submit(value: List<File>) {
            files = value
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FileHolder {
            val button = MaterialButton(parent.context).apply {
                isAllCaps = false
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                textSize = 18f
                minHeight = dp(64)
                isFocusable = true
                isFocusableInTouchMode = true
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            return FileHolder(button)
        }

        override fun onBindViewHolder(holder: FileHolder, position: Int) {
            val file = files[position]
            holder.bind(file)
        }

        override fun getItemCount(): Int = files.size
    }

    private inner class FileHolder(
        private val button: MaterialButton
    ) : RecyclerView.ViewHolder(button) {
        fun bind(file: File) {
            val isSelected = file in selected
            button.text = buildString {
                if (file.isDirectory) append("[目录] ") else if (isSelected) append("[已选] ")
                append(file.name)
            }
            button.setOnClickListener { open(file) }
            button.setOnFocusChangeListener { _, focused ->
                button.setBackgroundColor(
                    when {
                        isSelected -> 0xFF315747.toInt()
                        focused -> 0xFF35435A.toInt()
                        else -> 0xFF20262F.toInt()
                    }
                )
            }
            button.setBackgroundColor(
                when {
                    isSelected -> 0xFF315747.toInt()
                    else -> 0xFF20262F.toInt()
                }
            )
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
