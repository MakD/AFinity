package com.makd.afinity.homebutton

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import com.makd.afinity.homebutton.shared.HomeButtonCalls
import com.makd.afinity.homebutton.shared.HomeButtonReply
import com.makd.afinity.homebutton.shared.toBundle
import com.makd.afinity.homebutton.shared.toMusicBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class HomeButtonStateProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        val isSameSigner =
            context.packageManager.checkSignatures(Binder.getCallingUid(), Process.myUid()) ==
                PackageManager.SIGNATURE_MATCH
        val caller = callingPackage
        return runBlocking(Dispatchers.Main) {
            val manager = context.homeButtonApp.manager
            when (val reply = HomeButtonCalls(manager).handle(method, caller, isSameSigner, arg)) {
                is HomeButtonReply.State -> reply.state.toBundle()
                HomeButtonReply.MusicSessions -> manager.otherAppSessions.tokens.toMusicBundle()
                HomeButtonReply.Done -> Bundle.EMPTY
                HomeButtonReply.Refused ->
                    throw SecurityException("$caller isn't signed with the same key")
                HomeButtonReply.UnknownMethod -> null
            }
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
