package com.fixora.app

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.File

/**
 * Android test-APK-only local fixture. It uses real URI grants, provider calls
 * and a private temporary file, not user documents or simulated production metrics.
 */
class SelectedFileFixtureProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.fixora.app.debug.test.fixture.documents"
        const val TARGET = "com.fixora.app.debug"
        val URI: Uri = DocumentsContract.buildDocumentUri(AUTHORITY, "fixture")
        val DIRECTORY: Uri = DocumentsContract.buildDocumentUri(AUTHORITY, "directory")
        private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION
        private const val WRITE = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
    private val file get() = File(requireNotNull(context).cacheDir, "selected-file-fixture.txt")
    override fun onCreate() = true
    private fun requireGrant(uri: Uri, flag: Int) {
        check(uri == URI || uri == DIRECTORY)
        if (requireNotNull(context).checkUriPermission(uri,Binder.getCallingPid(),Binder.getCallingUid(),flag) != PackageManager.PERMISSION_GRANTED)
            throw SecurityException("Fixture grant missing")
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        requireGrant(uri,READ)
        val columns = projection?.toList()?.toTypedArray() ?: arrayOf(Document.COLUMN_DISPLAY_NAME,Document.COLUMN_SIZE,Document.COLUMN_MIME_TYPE,Document.COLUMN_FLAGS)
        val cursor = MatrixCursor(columns)
        if(uri == DIRECTORY || file.exists()) {
            val values=columns.map {
                when(it) {
                    Document.COLUMN_DISPLAY_NAME -> if(uri == DIRECTORY) "fixture-folder" else file.name
                    Document.COLUMN_SIZE -> if(uri == DIRECTORY) null else file.length()
                    Document.COLUMN_MIME_TYPE -> if(uri == DIRECTORY) Document.MIME_TYPE_DIR else "text/plain"
                    Document.COLUMN_FLAGS -> Document.FLAG_SUPPORTS_DELETE
                    Document.COLUMN_DOCUMENT_ID -> if(uri == DIRECTORY) "directory" else "fixture"
                    else -> null
                }
            }
            cursor.addRow(values)
        }
        return cursor
    }
    override fun getType(uri: Uri): String = if(uri == DIRECTORY) Document.MIME_TYPE_DIR else "text/plain"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val ctx = requireNotNull(context)
        if(method == "android:deleteDocument") {
            @Suppress("DEPRECATION")
            val uri = extras?.getParcelable<Uri>("uri") ?: throw IllegalArgumentException("Missing URI")
            requireGrant(uri,WRITE)
            check(uri == URI && file.delete()) { "Fixture not deleted" }
            return Bundle()
        }
        // Only ADB shell can control fixtures. No methods touch files outside this fixture.
        if(Binder.getCallingUid() != 2000) throw SecurityException("Shell-only fixture control")
        when(method) {
            "reset" -> {
                ctx.revokeUriPermission(URI,READ or WRITE);ctx.revokeUriPermission(DIRECTORY,READ or WRITE)
                file.writeText("hello fixture")
                ctx.grantUriPermission(TARGET,URI,READ or WRITE)
                ctx.grantUriPermission(TARGET,DIRECTORY,READ or WRITE)
            }
            "revoke" -> ctx.revokeUriPermission(URI,READ or WRITE)
            "readOnly" -> {ctx.revokeUriPermission(URI,READ or WRITE);ctx.grantUriPermission(TARGET,URI,READ)}
            "change" -> file.appendText(" changed")
            "cleanup" -> {ctx.revokeUriPermission(URI,READ or WRITE);ctx.revokeUriPermission(DIRECTORY,READ or WRITE);file.delete()}
            else -> throw UnsupportedOperationException(method)
        }
        return Bundle().apply { putBoolean("exists",file.exists());putLong("size",if(file.exists())file.length() else -1) }
    }
}
