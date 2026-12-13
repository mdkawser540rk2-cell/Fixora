package com.fixora.app

import android.net.Uri
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.os.SystemClock
import java.io.File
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

    private fun fixture(method: String): Bundle {
        val control = SelectedFileFixtureProvider.CONTROL
        fun hasControlGrant() = context.checkUriPermission(control, Process.myPid(), Process.myUid(),
            Intent.FLAG_GRANT_READ_URI_PERMISSION) == PackageManager.PERMISSION_GRANTED
        // am instrument force-stops the target and clears temporary grants. Signal
        // the host from the running test, then wait for a fresh, real Android grant.
        if (!hasControlGrant()) {
            val ready = File(context.filesDir, "saf-fixture-ready")
            ready.writeText(Process.myPid().toString())
            val deadline = SystemClock.elapsedRealtime() + 90_000L
            while (!hasControlGrant() && SystemClock.elapsedRealtime() < deadline) {
                Thread.sleep(100)
            }
        }
        assertTrue("Fresh fixture control grant missing after instrumentation start", hasControlGrant())
        val result = checkNotNull(context.contentResolver.call(control, method, null, null)) {
            "Missing fixture response: $method"
        }
        assertTrue("Fixture control failed: $method $result", result.getBoolean("fixture_ok"))
        return result
    }

    @Test fun actualUriMetadataAndExplicitConfirmation() = runBlocking {
        assertTrue(fixture("reset").getBoolean("exists"))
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
        } finally { fixture("cleanup") }
    }

    @Test fun revokedReadOnlyDirectoryAndChangedDocumentAreBlocked() = runBlocking {
        fixture("reset")
        try {
            val selected=readPicked(context,uri)
            assertFalse(selected.failed)
            fixture("revoke")
            assertTrue(readPicked(context,uri).failed)
            assertFalse(deletePicked(context,selected,true))
            fixture("readOnly")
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
