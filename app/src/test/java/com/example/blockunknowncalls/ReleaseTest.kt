package com.example.blockunknowncalls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseTest {
    private val hash = "a".repeat(64)

    private fun json(tag: String, digest: String = "\"sha256:$hash\"", name: String = "$tag.apk") =
        """{"tag_name":"$tag","assets":[{"name":"x.txt","browser_download_url":"https://x/x.txt"},
           {"name":"$name","browser_download_url":"https://x/app.apk","digest":$digest}]}"""

    @Test
    fun `compara versoes por numero`() {
        assertTrue(Release.compareVersions("4.10", "4.9") > 0)
        assertTrue(Release.compareVersions("4.9", "5") < 0)
        assertEquals(0, Release.compareVersions("5", "5.0"))
    }

    @Test
    fun `acha o APK de uma versao maior`() {
        assertEquals(Release("5.1", "https://x/app.apk", hash), Release.newerThan("5.0", json("v5.1")))
        assertEquals("5", Release.newerThan("4.0", json("v5"))?.version)
    }

    @Test
    fun `ignora versao igual ou menor e release incompleto`() {
        assertNull(Release.newerThan("5.0", json("v5.0")))
        assertNull(Release.newerThan("5.0", json("v4")))
        assertNull(Release.newerThan("5.0", json("v6", digest = "null")))
        assertNull(Release.newerThan("5.0", json("v6", name = "outro.apk")))
        assertNull(Release.newerThan("5.0", """{"tag_name":"v6","assets":[]}"""))
        assertNull(Release.newerThan("5.0", """{"message":"Not Found"}"""))
        assertNull(Release.newerThan("5.0", "<html>"))
    }
}
