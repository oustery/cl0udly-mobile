package app.ocmobile

import app.ocmobile.data.Devices
import app.ocmobile.data.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Fixes found by the audit: the update's APK is checked against GitHub's checksum, and IPv6 addresses get their port. */
class SecurityFixesTest {
    private val sum = "a".repeat(64)

    private fun api(digest: String?) = """
        [{"tag_name":"v0.0.6-beta-1","name":"v0.0.6 beta-1","body":"notes","draft":false,"html_url":"https://x/r",
          "assets":[
            {"name":"cl0udly-mobile-v0.0.6-beta-1-armv7.apk.zip","browser_download_url":"https://x/z","size":5,"digest":"sha256:${"b".repeat(64)}"},
            {"name":"cl0udly-mobile-v0.0.6-beta-1.apk","browser_download_url":"https://x/a.apk","size":1000${if (digest == null) "" else ",\"digest\":\"$digest\""}}
          ]}]
    """.trimIndent()

    @Test fun updateTakesTheChecksumGitHubGivesForTheMainApk() {
        val r = Updater.parseReleases(api("sha256:$sum"), is64 = true)!!
        assertEquals("https://x/a.apk", r.apkUrl)
        assertEquals(sum, r.sha256)
        assertEquals(1000L, r.size)
    }

    @Test fun missingOrMalformedDigestGivesNoChecksumInsteadOfAWrongOne() {
        assertNull(Updater.parseReleases(api(null), is64 = true)!!.sha256)
        assertNull(Updater.parseReleases(api("sha512:abc"), is64 = true)!!.sha256)
        assertNull(Updater.parseReleases(api("sha256:XYZ"), is64 = true)!!.sha256)
    }

    @Test fun thirtyTwoBitPhonesGetNoMainApk() {
        assertNull(Updater.parseReleases(api("sha256:$sum"), is64 = false))
    }

    @Test fun feedHasNoChecksum() {
        val xml = """<feed><entry><link href="https://github.com/mistqkw/cl0udly-mobile/releases/tag/v0.0.6-beta-1"/><title>v0.0.6 beta-1</title><content>ok</content></entry></feed>"""
        val r = Updater.parseFeed(xml)!!
        assertEquals("v0.0.6-beta-1", r.tag)
        assertNull(r.sha256)
    }

    @Test fun addressWithoutPortGetsTheDefaultPort() {
        assertEquals("http://192.168.0.5:4096", Devices.normalize("192.168.0.5"))
        assertEquals("http://192.168.0.5:5000", Devices.normalize("http://192.168.0.5:5000/"))
        assertEquals("https://example.com", Devices.normalize("https://example.com"))
    }

    @Test fun ipv6AddressGetsBracketsAndPort() {
        assertEquals("http://[::1]:4096", Devices.normalize("[::1]"))
        assertEquals("http://[fe80::1]:4096", Devices.normalize("http://[fe80::1]"))
        assertEquals("http://[fe80::1]:4100", Devices.normalize("http://[fe80::1]:4100"))
        assertEquals("http://[::1]:4096", Devices.normalize("::1"))
    }

    @Test fun hostOfIpv6AddressHasNoBracketsOrPort() {
        assertEquals("192.168.0.5", Devices.host("http://192.168.0.5:4096"))
        assertEquals("fe80::1", Devices.host("http://[fe80::1]:4096"))
        assertEquals("fe80::1", Devices.host("http://[fe80::1]"))
    }
}
