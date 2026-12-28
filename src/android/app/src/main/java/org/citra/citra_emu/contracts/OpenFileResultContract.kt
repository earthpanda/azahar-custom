// Copyright 2023-2026 Citra Emulator Project / Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

package org.citra.citra_emu.contracts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import org.citra.citra_emu.storage.StoragePickerActivity
import org.citra.citra_emu.utils.BuildUtil

class OpenFileResultContract(
    private val extensions: ArrayList<String> = arrayListOf()
) : ActivityResultContract<Boolean?, Intent?>() {
    override fun createIntent(context: Context, input: Boolean?): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("application/octet-stream")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, input)
            .putStringArrayListExtra(StoragePickerActivity.EXTRA_ALLOWED_EXTENSIONS, extensions)
            .let { intent ->
                if (!BuildUtil.isGooglePlayBuild) {
                    intent.setClass(context, StoragePickerActivity::class.java)
                } else {
                    intent.withStorageFallback(context)
                }
            }

    override fun parseResult(resultCode: Int, intent: Intent?): Intent? =
        intent.takeIf { resultCode == Activity.RESULT_OK }
}

class OpenDirectoryResultContract : ActivityResultContract<Uri?, Uri?>() {
    private val platform = ActivityResultContracts.OpenDocumentTree()

    override fun createIntent(context: Context, input: Uri?): Intent =
        platform.createIntent(context, input).let { intent ->
            if (!BuildUtil.isGooglePlayBuild) {
                intent.setClass(context, StoragePickerActivity::class.java)
            } else {
                intent.withStorageFallback(context)
            }
        }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        platform.parseResult(resultCode, intent)
}

private fun Intent.withStorageFallback(context: Context): Intent =
    if (resolveActivity(context.packageManager) == null) {
        setClass(context, StoragePickerActivity::class.java)
    } else {
        this
    }
