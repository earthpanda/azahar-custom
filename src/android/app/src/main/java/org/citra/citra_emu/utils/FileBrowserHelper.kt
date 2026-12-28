// Copyright 2023 Citra Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

package org.citra.citra_emu.utils

import android.content.Context
import android.content.Intent
import androidx.documentfile.provider.DocumentFile
import java.io.File
import org.citra.citra_emu.storage.StoragePickerActivity

object FileBrowserHelper {
    fun getSelectedFiles(
        result: Intent,
        context: Context,
        extension: List<String?>
    ): Array<String>? {
        val clipData = result.clipData
        val files: MutableList<DocumentFile?> = ArrayList()
        val localPaths = result.getStringArrayListExtra(StoragePickerActivity.EXTRA_SELECTED_LOCAL_PATHS)
        if (localPaths != null) {
            localPaths.forEach { files.add(DocumentFile.fromFile(File(it))) }
        } else if (clipData == null) {
            result.data?.let { files.add(FileUtil.singleDocumentFile(it)) }
        } else {
            for (i in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(i)
                files.add(FileUtil.singleDocumentFile(item.uri))
            }
        }
        if (files.isNotEmpty()) {
            val filePaths: MutableList<String> = ArrayList()
            for (i in files.indices) {
                val file = files[i]
                val filename = file?.name
                val extensionStart = filename?.lastIndexOf('.') ?: 0
                if (extensionStart > 0) {
                    val fileExtension = filename?.substring(extensionStart + 1)
                    if (fileExtension != null && extension.any {
                            it.equals(fileExtension, ignoreCase = true)
                        }
                    ) {
                        filePaths.add(file?.uri.toString())
                    }
                }
            }
            return if (filePaths.isEmpty()) null else filePaths.toTypedArray<String>()
        }
        return null
    }
}
