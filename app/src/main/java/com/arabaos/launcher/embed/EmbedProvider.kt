package com.arabaos.launcher.embed

import android.content.ContentProvider
import android.content.ContentValues
import android.net.Uri
import android.os.Binder
import android.os.Bundle

/** Yalnızca ADB kabuğundaki yardımcının kendini tanıtması için; veri vermez */
class EmbedProvider : ContentProvider() {
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != "hello" || Binder.getCallingUid() != 2000) return null
        val server = extras?.getBinder("server") ?: return null
        return Embed.connected(arg, server)?.let { Bundle().apply { putBinder("app", it) } }
    }
    override fun onCreate() = true
    override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
    override fun getType(u: Uri): String? = null
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}
