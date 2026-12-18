package com.audiocapture.subs.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateRepositoryTest {

    private val release = """
        {
          "tag_name": "v142",
          "name": "Live Subs 0.3.42",
          "body": "Faster subtitles\n",
          "assets": [
            {"name": "notes.txt", "browser_download_url": "https://example.com/notes.txt", "size": 10},
            {"name": "live-subs.apk", "browser_download_url": "https://example.com/live-subs.apk", "size": 38668546}
          ]
        }
    """.trimIndent()

    @Test
    fun `parses version, notes and the apk asset`() {
        val update = UpdateRepository.parseRelease(release)!!
        assertEquals(142, update.versionCode)
        assertEquals("Live Subs 0.3.42", update.versionName)
        assertEquals("Faster subtitles", update.notes)
        assertEquals("https://example.com/live-subs.apk", update.downloadUrl)
        assertEquals(38_668_546L, update.sizeBytes)
    }

    @Test
    fun `releases without an apk or a numeric tag are ignored`() {
        assertNull(UpdateRepository.parseRelease("""{"tag_name": "v5", "assets": []}"""))
        assertNull(UpdateRepository.parseRelease(release.replace("v142", "latest")))
        assertNull(UpdateRepository.parseRelease("not json"))
    }

    @Test
    fun `version codes come from v-prefixed tags`() {
        assertEquals(7, UpdateRepository.parseVersionCode("v7"))
        assertEquals(7, UpdateRepository.parseVersionCode("7"))
        assertNull(UpdateRepository.parseVersionCode("v1.2"))
    }
}
