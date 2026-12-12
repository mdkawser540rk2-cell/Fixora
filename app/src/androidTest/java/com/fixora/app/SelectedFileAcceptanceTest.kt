package com.fixora.app

import android.net.Uri
import android.os.ParcelFileDescriptor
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

    private fun fixture(method: String): String {
        val fd=instrumentation.uiAutomation.executeShellCommand("sh -c 'content call --uri content://com.fixora.app.debug.test.fixture.documents --method $method 2>&1'")
        val output=ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().use{it.readText()}
        assertTrue("Fixture control failed: $method $output",output.contains("fixture_ok=true") && !output.contains("Exception"))
        return output
    }

    @Test fun actualUriMetadataAndExplicitConfirmation() = runBlocking {
        fixture("reset")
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
