package app.ocmobile

import app.ocmobile.api.SseData
import app.ocmobile.api.seg
import app.ocmobile.data.BugReport
import app.ocmobile.data.Device
import app.ocmobile.data.MemoryIO
import app.ocmobile.data.computerUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Network fixes from the audit: archive paths, sync address scheme, log masking, path escaping, event framing. */
class NetworkFixesTest {
    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            for ((name, text) in entries) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
        }
        return bos.toByteArray()
    }

    private fun base(): File = File.createTempFile("memtest", "").apply { delete(); mkdirs(); deleteOnExit() }

    @Test fun zipEntryInSiblingFolderWithSameStartIsRefused() {
        val b = base()
        val to = File(b, "sync-memory").apply { mkdirs() }
        MemoryIO.unzip(zip("../sync-memory-evil/x.md" to "pwned").inputStream(), to)
        assertFalse(File(b, "sync-memory-evil/x.md").exists())
    }

    @Test fun zipEntryEscapingWithDotsIsRefused() {
        val b = base()
        val to = File(b, "sync-memory").apply { mkdirs() }
        MemoryIO.unzip(zip("../../evil.md" to "pwned", "memory/a.md" to "ok").inputStream(), to)
        assertFalse(File(b, "evil.md").exists())
        assertTrue(File(to, "memory/a.md").isFile)
    }

    @Test fun computerSyncAddressKeepsTheSchemeOfTheDevice() {
        assertEquals("https://pc.lan:4097", computerUrl(Device("1", "pc", "https://pc.lan:4096", "p")))
        assertEquals("http://192.168.0.5:4097", computerUrl(Device("1", "pc", "http://192.168.0.5:4096", "p")))
        assertEquals("http://[fe80::1]:4097", computerUrl(Device("1", "pc", "http://[fe80::1]:4096", "p")))
    }

    @Test fun logLinesLoseTheSecretsAndTheBridgePaths() {
        val known = listOf("serverpass123", "phonetoken0123456789abcdef")
        assertEquals("server ***", BugReport.scrub("server serverpass123", known))
        assertEquals("GET /llm/***/pollinations", BugReport.scrub("GET /llm/phonetoken0123456789abcdef/pollinations", known))
        assertEquals("GET /preview/***/index.html", BugReport.scrub("GET /preview/9f8e7d6c5b4a39281706/index.html", known))
        assertEquals("key ***", BugReport.scrub("key sk-abcdefghijklmnop", known))
        assertEquals("password=***", BugReport.scrub("password=hunter2", known))
    }

    @Test fun idsInPathsCannotChangeTheRoute() {
        assertEquals("a%2F..%2Fb%3Fc%23d", seg("a/../b?c#d"))
        assertEquals("ses_abc-1", seg("ses_abc-1"))
        assertEquals("a%20b", seg("a b"))
    }

    @Test fun eventDataLinesAreJoinedWithNewlines() {
        val sse = SseData()
        assertEquals(null, sse.line("data: {\"a\":"))
        assertEquals(null, sse.line("data: 1}"))
        assertEquals("{\"a\":\n1}", sse.line(""))
        assertEquals(null, sse.line(""))
    }

    @Test fun eventsAreSeparatedByBlankLines() {
        val sse = SseData()
        assertEquals(null, sse.line("data: one"))
        assertEquals("one", sse.line(""))
        assertEquals(null, sse.line("data:two"))
        assertEquals("two", sse.line(""))
    }
}
