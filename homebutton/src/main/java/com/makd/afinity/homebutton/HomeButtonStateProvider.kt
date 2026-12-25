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
        val reply =
            runBlocking(Dispatchers.Main) {
                HomeButtonCalls(context.homeButtonApp.manager)
                    .handle(method, caller, isSameSigner, arg)
            }
        return when (reply) {
            is HomeButtonReply.State -> reply.state.toBundle()
            HomeButtonReply.Done -> Bundle.EMPTY
            HomeButtonReply.Refused ->
                throw SecurityException("$caller isn't signed with the same key")
            HomeButtonReply.UnknownMethod -> null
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
