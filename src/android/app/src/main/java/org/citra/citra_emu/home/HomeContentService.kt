package org.citra.citra_emu.home

import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.res.XmlResourceParser
import android.os.BadParcelableException
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import org.citra.citra_emu.R
import org.citra.citra_emu.ui.main.MainActivity
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser

class HomeContentService : Service() {
    private val launcher by lazy { ComponentName(this, MainActivity::class.java) }
    private val worker = HandlerThread("HomeContent")
    private lateinit var messenger: Messenger

    override fun onCreate() {
        super.onCreate()
        worker.start()
        messenger = Messenger(Handler(worker.looper, ::reply))
    }

    override fun onBind(intent: Intent) = messenger.binder

    override fun onDestroy() {
        worker.quit()
        super.onDestroy()
    }

    private fun reply(request: Message): Boolean {
        if (request.what != REQUEST || request.sendingUid < 0) return true
        val caller = request.replyTo ?: return true
        val grid = try {
            val data = request.data
            val component = data.getString("component")?.let(ComponentName::unflattenFromString)
            if (data.getInt("protocolMajor") != 1 || component != launcher) return true
            data.getBoolean("mediaGrid")
        } catch (_: BadParcelableException) {
            return true
        }

        val snapshot = snapshot(grid)
        try {
            caller.send(Message.obtain(null, SNAPSHOT).apply {
                arg1 = request.arg1
                this.data = Bundle().apply { putString("snapshot", snapshot) }
            })
        } catch (_: RemoteException) {
            // The requester may have unbound while the snapshot was being prepared.
        } catch (_: SecurityException) {
            // The requester's callback is no longer accessible.
        }
        return true
    }

    private fun snapshot(grid: Boolean): String {
        val library = HomeLibrary.read(this)
        val items = JSONArray()
        val limit = if (grid) 9 else 6
        resources.getXml(R.xml.home_grid).use { xml ->
            var event = xml.next()
            while (event != XmlPullParser.END_DOCUMENT && items.length() < limit) {
                if (event == XmlPullParser.START_TAG && xml.name == "item") {
                    val id = xml.text("id")
                    val item = JSONObject()
                        .put("id", id)
                        .put("title", if (id == "library") getString(library.title) else xml.text("title"))
                        .put("activity", launcher.flattenToShortString())
                        .put("actionId", xml.text("actionId"))
                    val image = xml.getAttributeResourceValue(null, "image", 0)
                    if (image != 0) item.put("image", "android.resource://$packageName/$image")
                    if (grid) {
                        item.put("group", xml.text("group"))
                            .put("showCaption", xml.getAttributeBooleanValue(null, "showCaption", false))
                            .put("imageAsBackground", xml.getAttributeBooleanValue(null, "imageAsBackground", false))
                    }
                    items.put(item)
                }
                event = xml.next()
            }
        }
        return JSONObject()
            .put("protocolMajor", 1)
            .put("snapshotId", "library-${library.name.lowercase()}")
            .put("template", if (grid) "media_grid" else "media_row")
            .put("title", getString(R.string.home_card_title))
            .put("privacy", "public")
            .put("ttlSeconds", 30)
            .put("items", items)
            .toString()
    }

    private fun XmlResourceParser.text(attribute: String): String {
        val resource = getAttributeResourceValue(null, attribute, 0)
        return if (resource != 0) getString(resource) else getAttributeValue(null, attribute).orEmpty()
    }

    companion object {
        private const val REQUEST = 1
        private const val SNAPSHOT = 2
        const val ACTION_ID = "com.gentv.tv.home.ACTION_ID"
    }
}
