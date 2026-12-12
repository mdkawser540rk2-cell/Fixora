package com.fixora.app.feature

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fixora.app.R
import com.fixora.app.core.ui.*
import kotlinx.coroutines.*
import android.os.CancellationSignal
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal data class Picked(val uri: Uri, val name: String?, val size: Long?, val mime: String?, val deletable: Boolean, val failed: Boolean = false)

internal suspend fun readPicked(context: Context, uri: Uri): Picked {
    return try {
        if (uri.scheme != "content" || !DocumentsContract.isDocumentUri(context, uri) ||
            context.checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED
        ) return Picked(uri,null,null,null,false,true)
        withTimeoutOrNull(5000) {
            suspendCancellableCoroutine<Picked> { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                Dispatchers.IO.dispatch(kotlin.coroutines.EmptyCoroutineContext, Runnable {
                    try {
                        val value = context.contentResolver.query(uri,
                            arrayOf(Document.COLUMN_DISPLAY_NAME,Document.COLUMN_SIZE,Document.COLUMN_MIME_TYPE,Document.COLUMN_FLAGS),
                            null,null,null,signal)?.use { cursor ->
                            if (!cursor.moveToFirst()) return@use null
                            fun str(key: String): String? = cursor.getColumnIndex(key).takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getString(it) }
                            fun long(key: String): Long? = cursor.getColumnIndex(key).takeIf { it >= 0 && !cursor.isNull(it) }?.let { cursor.getLong(it) }
                            val name = str(Document.COLUMN_DISPLAY_NAME)?.take(256)
                            val mime = str(Document.COLUMN_MIME_TYPE)?.take(128)
                            // A selected file is not a directory tree. Never offer recursive deletion.
                            val canDelete = !name.isNullOrBlank() && !mime.isNullOrBlank() && mime != Document.MIME_TYPE_DIR &&
                                ((long(Document.COLUMN_FLAGS) ?: 0L) and Document.FLAG_SUPPORTS_DELETE.toLong()) != 0L &&
                                context.checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED
                            Picked(uri,name,long(Document.COLUMN_SIZE)?.takeIf{it>=0},mime,canDelete)
                        } ?: Picked(uri,null,null,null,false,true)
                        if (continuation.isActive) continuation.resume(value)
                    } catch (e: Exception) { if (continuation.isActive) continuation.resumeWithException(e) }
                })
            }
        } ?: Picked(uri,null,null,null,false,true)
    } catch (e: CancellationException) { throw e } catch (_: Exception) { Picked(uri,null,null,null,false,true) }
}

/** Re-read exact selected document after explicit confirmation; no write on stale/revoked metadata. */
internal suspend fun deletePicked(context: Context, selected: Picked, confirmed: Boolean): Boolean {
    if (!confirmed || selected.failed || !selected.deletable) return false
    return try {
        withContext(Dispatchers.IO) {
            val current = readPicked(context, selected.uri)
            if (current.failed || !current.deletable || current.name != selected.name ||
                current.size != selected.size || current.mime != selected.mime) return@withContext false
            ensureActive()
            DocumentsContract.deleteDocument(context.contentResolver, selected.uri)
        }
    } catch (e: CancellationException) { throw e }
      catch (_: Exception) { false }
}

@Composable fun SelectedFilesPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var files by remember { mutableStateOf<List<Picked>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var large by remember { mutableStateOf(false) }
    var limited by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf<Picked?>(null) }
    var message by remember { mutableStateOf<Int?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    fun refresh(uris: List<Uri>) {
        job?.cancel(); selected=uris; loading=true; files=emptyList()
        job=scope.launch {
            try {
                // Bounded list; sequential queries prevent a provider from flooding the IO pool.
                files=uris.map { readPicked(context,it) }.sortedByDescending { it.size ?: -1 }
            } finally { if (isActive) loading=false }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) { limited=uris.size>100; message=null; refresh(uris.distinct().take(100)) }
    }
    SectionHeader(copy(R.string.file_title)); Supporting(copy(R.string.file_body))
    PrimaryAction(copy(R.string.file_pick), !loading) {
        try { picker.launch(arrayOf("*/*")) } catch (_: Exception) { message=R.string.file_error }
    }
    if(limited) Supporting(copy(R.string.file_limit))
    if(selected.isNotEmpty()) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Checkbox(checked=large,onCheckedChange={large=it})
            Text(copy(R.string.file_large),color=MaterialTheme.colorScheme.onSurface)
        }
        TextButton(onClick={refresh(selected)},enabled=!loading,modifier=Modifier.heightIn(min=48.dp)) { Text(copy(R.string.file_refresh)) }
        TextButton(onClick={job?.cancel();selected=emptyList();files=emptyList();loading=false;limited=false;message=null},enabled=!deleting,modifier=Modifier.heightIn(min=48.dp)) { Text(copy(R.string.file_clear)) }
    }
    if(loading) Supporting(copy(R.string.loading))
    message?.let { Supporting(copy(it)) }
    val shown=files.filter { !large || (it.size ?: -1)>=104857600 }
    if(!loading && selected.isNotEmpty() && shown.isEmpty()) Supporting(copy(R.string.file_none))
    for(file in shown) {
        Rule()
        Text(file.name ?: copy(R.string.file_unknown),style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.onSurface)
        if(file.failed) Supporting(copy(R.string.file_error))
        else {
            Supporting((file.size?.let { bytesText(it) } ?: copy(R.string.file_unknown))+" · "+(file.mime ?: copy(R.string.file_unknown)))
            if(file.deletable) TextButton(onClick={confirmation=file},enabled=!loading,modifier=Modifier.heightIn(min=48.dp)) { Text(copy(R.string.file_delete),color=MaterialTheme.colorScheme.error) }
        }
    }
    confirmation?.let { file ->
        AlertDialog(onDismissRequest={confirmation=null},title={Text(copy(R.string.file_delete))},
            text={Text(copy(R.string.file_confirm,file.name ?: copy(R.string.file_unknown)))},
            dismissButton={TextButton(onClick={confirmation=null}){Text(copy(R.string.file_cancel))}},
            confirmButton={TextButton(onClick={
                confirmation=null; loading=true; deleting=true
                job=scope.launch {
                    val success=deletePicked(context,file,confirmed=true)
                    deleting=false
                    message=if(success) R.string.file_deleted else R.string.file_delete_failed
                    refresh(if(success) selected.filterNot{it==file.uri} else selected)
                }
            }){Text(copy(R.string.file_delete),color=MaterialTheme.colorScheme.error)}})
    }
}
