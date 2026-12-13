package com.fixora.app

import android.net.Uri
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fixora.app.feature.readPicked
import com.fixora.app.feature.deletePicked
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectedFileAcceptanceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val uri get() = SelectedFileFixtureProvider.URI

    private fun permission(flags: Int): Int = context.checkUriPermission(uri, Process.myPid(), Process.myUid(), flags)
    private fun fixture(method: String): Bundle {
        val control = SelectedFileFixtureProvider.CONTROL
        val result = checkNotNull(context.contentResolver.call(control, method, null, null)) {
            "Missing fixture response: $method"
        }
        assertTrue("Fixture control failed: $method $result", result.getBoolean("fixture_ok"))
        return result
    }

    @Test fun actualUriMetadataAndExplicitConfirmation() = runBlocking {
        val initial = fixture("reset")
        assertTrue(initial.getBoolean("exists"))
        assertTrue(initial.getBoolean("read_granted"))
        assertTrue(initial.getBoolean("write_granted"))
        assertEquals(PackageManager.PERMISSION_GRANTED, permission(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
        try {
            val selected=readPicked(context,uri)
            assertFalse(selected.failed)
            assertEquals("selected-file-fixture.txt",selected.name)
            assertEquals(13L,selected.size)
            assertEquals("text/plain",selected.mime)
            assertTrue(selected.deletable)
            assertFalse(deletePicked(context,selected,confirmed=false))
            assertEquals(13L,readPicked(context,uri).size)
            assertTrue(deletePicked(context,selected,confirmed=true))
            assertTrue(readPicked(context,uri).failed)
            assertFalse(fixture("state").getBoolean("exists"))
        } finally { fixture("cleanup") }
    }

    @Test fun revokedReadOnlyDirectoryAndChangedDocumentAreBlocked() = runBlocking {
        val initial = fixture("reset")
        assertTrue(initial.getBoolean("read_granted") && initial.getBoolean("write_granted"))
        assertEquals(PackageManager.PERMISSION_GRANTED, permission(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
        try {
            val selected=readPicked(context,uri)
            assertFalse(selected.failed)
            val revoked = fixture("revoke")
            assertFalse(revoked.getBoolean("read_granted"))
            assertFalse(revoked.getBoolean("write_granted"))
            assertEquals(PackageManager.PERMISSION_DENIED, permission(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            assertEquals(PackageManager.PERMISSION_DENIED, permission(Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
            assertTrue(readPicked(context,uri).failed)
            assertFalse(deletePicked(context,selected,true))
            val readGrant = fixture("readOnly")
            assertTrue(readGrant.getBoolean("read_granted"))
            assertFalse(readGrant.getBoolean("write_granted"))
            assertEquals(PackageManager.PERMISSION_GRANTED, permission(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            assertEquals(PackageManager.PERMISSION_DENIED, permission(Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
            val readOnly=readPicked(context,uri)
            assertFalse(readOnly.failed)
            assertFalse(readOnly.deletable)
            assertFalse(deletePicked(context,selected,true))
            fixture("reset")
            val directory=readPicked(context,SelectedFileFixtureProvider.DIRECTORY)
            assertFalse(directory.failed)
            assertFalse(directory.deletable)
            assertFalse(deletePicked(context,directory,true))
            val before=readPicked(context,uri)
            fixture("change")
            assertFalse(deletePicked(context,before,true))
            assertEquals(21L,readPicked(context,uri).size)
            assertTrue(readPicked(context,Uri.parse("file:///invalid")).failed)
        } finally { fixture("cleanup") }
    }
}
